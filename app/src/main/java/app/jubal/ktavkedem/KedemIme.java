package app.jubal.ktavkedem;

import android.app.Dialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.inputmethodservice.InputMethodService;
import android.media.AudioManager;
import android.os.Build;
import android.os.IBinder;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.text.InputType;
import android.view.KeyEvent;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputMethodManager;

/** The keyboard service that Android talks to. */
public final class KedemIme extends InputMethodService
        implements KeyboardView.Listener, SharedPreferences.OnSharedPreferenceChangeListener {

    private SharedPreferences sp;
    private Prefs.Values values;
    private KeyboardView view;
    private Vibrator vibrator;
    private AudioManager audio;
    private int page = Layouts.LETTERS;

    @Override public void onCreate() {
        super.onCreate();
        sp = Prefs.get(this);
        values = Prefs.load(sp);
        sp.registerOnSharedPreferenceChangeListener(this);
        vibrator = (Vibrator) getSystemService(VIBRATOR_SERVICE);
        audio = (AudioManager) getSystemService(AUDIO_SERVICE);
    }

    @Override public void onDestroy() {
        sp.unregisterOnSharedPreferenceChangeListener(this);
        super.onDestroy();
    }

    @Override public View onCreateInputView() {
        view = new KeyboardView(this, this);
        view.configure(values, values.script, page);
        return view;
    }

    /** Never the full-screen editing mode (in landscape it would hide the chat). */
    @Override public boolean onEvaluateFullscreenMode() {
        return false;
    }

    /** Show the keyboard even on phones with a physical keypad (like the Qin). */
    @Override public boolean onEvaluateInputViewShown() {
        super.onEvaluateInputViewShown();
        return true;
    }

    @Override public void onStartInputView(EditorInfo info, boolean restarting) {
        super.onStartInputView(info, restarting);
        values = Prefs.load(sp);
        if (!restarting) {
            int cls = info.inputType & InputType.TYPE_MASK_CLASS;
            boolean numbers = cls == InputType.TYPE_CLASS_NUMBER || cls == InputType.TYPE_CLASS_PHONE
                    || cls == InputType.TYPE_CLASS_DATETIME;
            page = numbers ? Layouts.MORE : Layouts.LETTERS;
        }
        if (view != null) {
            view.setEnterIcon(enterIconFor(info));
            view.configure(values, values.script, page);
        }
        tintNavigationBar();
    }

    @Override public void onSharedPreferenceChanged(SharedPreferences p, String key) {
        values = Prefs.load(p);
        if (view != null) view.configure(values, values.script, page);
    }

    // ---------------------------------------------------------------- keys

    @Override public void onKey(Key key) {
        InputConnection ic = getCurrentInputConnection();
        switch (key.type) {
            case Key.CHAR:
                if (ic != null) ic.commitText(key.text, 1);
                break;
            case Key.SPACE:
                if (ic != null) ic.commitText(" ", 1);
                break;
            case Key.ENTER:
                enter();
                break;
            case Key.TO_SYMBOLS:
                setPage(Layouts.SYMBOLS);
                break;
            case Key.TO_LETTERS:
                setPage(Layouts.LETTERS);
                break;
            case Key.TO_MORE:
                setPage(Layouts.MORE);
                break;
            case Key.TO_WORDS:
                setPage(Layouts.WORDS);
                break;
            case Key.GLOBE:
                globe();
                break;
            default:
                break;
        }
    }

    @Override public void onBackspace() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        CharSequence selected = ic.getSelectedText(0);
        if (selected != null && selected.length() > 0) {
            ic.commitText("", 1);
        } else {
            // A key event lets the app delete a whole letter: these letters take two UTF-16 units.
            sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL);
        }
    }

    @Override public void onPress(Key key) {
        if (values.vibrate && vibrator != null && vibrator.hasVibrator()) {
            try {
                if (Build.VERSION.SDK_INT >= 26) {
                    vibrator.vibrate(VibrationEffect.createOneShot(15, VibrationEffect.DEFAULT_AMPLITUDE));
                } else {
                    vibrator.vibrate(15);
                }
            } catch (RuntimeException ignored) {
                // Some phones refuse; typing matters more than the buzz.
            }
        }
        if (values.sound && audio != null) {
            int fx = AudioManager.FX_KEYPRESS_STANDARD;
            if (key != null) {
                if (key.type == Key.BACKSPACE) fx = AudioManager.FX_KEYPRESS_DELETE;
                else if (key.type == Key.SPACE) fx = AudioManager.FX_KEYPRESS_SPACEBAR;
                else if (key.type == Key.ENTER) fx = AudioManager.FX_KEYPRESS_RETURN;
            }
            audio.playSoundEffect(fx, -1f);
        }
    }

    @Override public void onScript(String script) {
        page = Layouts.LETTERS;
        if (script.equals(values.script)) {
            if (view != null) view.configure(values, script, page);
        } else {
            sp.edit().putString(Prefs.SCRIPT, script).apply();
        }
    }

    @Override public void onHide() {
        requestHideSelf(0);
    }

    @Override public void onSettings(String page) {
        Intent i = new Intent(this, MainActivity.class);
        if (page != null) i.putExtra("page", page);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(i);
        requestHideSelf(0);
    }

    @Override public void onPicker() {
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (imm != null) imm.showInputMethodPicker();
    }

    /** Like Gboard's language key: the next script, and after the last one the next keyboard. */
    private void globe() {
        java.util.List<String> langs = values.langs;
        int i = langs.indexOf(values.script);
        if (i >= 0 && i < langs.size() - 1) {
            onScript(langs.get(i + 1));
        } else {
            // After the last language: the next keyboard. Next time, this one starts from its first language.
            if (!langs.get(0).equals(values.script)) sp.edit().putString(Prefs.SCRIPT, langs.get(0)).apply();
            nextKeyboard();
        }
    }

    private void setPage(int p) {
        page = p;
        if (view != null) view.configure(values, values.script, page);
    }

    private void enter() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        EditorInfo ei = getCurrentInputEditorInfo();
        int action = actionOf(ei);
        if (action != EditorInfo.IME_ACTION_NONE) {
            ic.performEditorAction(action);
        } else {
            sendKeyChar('\n');
        }
    }

    /** The editor action the Enter key should perform, or IME_ACTION_NONE for a new line. */
    private static int actionOf(EditorInfo ei) {
        if (ei == null) return EditorInfo.IME_ACTION_NONE;
        if ((ei.imeOptions & EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0) return EditorInfo.IME_ACTION_NONE;
        int action = ei.imeOptions & EditorInfo.IME_MASK_ACTION;
        if (action == EditorInfo.IME_ACTION_UNSPECIFIED) return EditorInfo.IME_ACTION_NONE;
        return action;
    }

    private static int enterIconFor(EditorInfo ei) {
        switch (actionOf(ei)) {
            case EditorInfo.IME_ACTION_SEND: return KeyboardView.ENTER_SEND;
            case EditorInfo.IME_ACTION_SEARCH: return KeyboardView.ENTER_SEARCH;
            case EditorInfo.IME_ACTION_GO:
            case EditorInfo.IME_ACTION_NEXT: return KeyboardView.ENTER_GO;
            case EditorInfo.IME_ACTION_DONE: return KeyboardView.ENTER_DONE;
            default: return KeyboardView.ENTER_RETURN;
        }
    }

    @SuppressWarnings("deprecation")
    private void nextKeyboard() {
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        boolean switched = false;
        try {
            if (Build.VERSION.SDK_INT >= 28) {
                switched = switchToNextInputMethod(false);
            } else if (imm != null) {
                IBinder token = windowToken();
                switched = token != null && imm.switchToNextInputMethod(token, false);
            }
        } catch (RuntimeException ignored) {
            switched = false;
        }
        if (!switched && imm != null) imm.showInputMethodPicker();
    }

    private IBinder windowToken() {
        Dialog d = getWindow();
        Window w = d == null ? null : d.getWindow();
        return w == null ? null : w.getAttributes().token;
    }

    /** Paint the navigation bar under the keyboard in the keyboard's colour. */
    @SuppressWarnings("deprecation")
    private void tintNavigationBar() {
        if (view == null) return;
        try {
            Dialog d = getWindow();
            Window w = d == null ? null : d.getWindow();
            if (w == null) return;
            w.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
            w.setNavigationBarColor(view.backgroundColor());
            if (Build.VERSION.SDK_INT >= 26) {
                View decor = w.getDecorView();
                int flags = decor.getSystemUiVisibility();
                if (view.isNight()) flags &= ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                else flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                decor.setSystemUiVisibility(flags);
            }
        } catch (RuntimeException ignored) {
            // Cosmetic only.
        }
    }
}
