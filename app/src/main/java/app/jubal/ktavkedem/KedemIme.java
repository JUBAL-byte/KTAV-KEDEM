package app.jubal.ktavkedem;

import android.app.Dialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.inputmethodservice.InputMethodService;
import android.media.AudioManager;
import android.os.Build;
import android.os.IBinder;
import android.os.SystemClock;
import android.util.Log;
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
import android.view.inputmethod.InputMethodSubtype;

/** The keyboard service that Android talks to. */
public final class KedemIme extends InputMethodService
        implements KeyboardView.Listener, SharedPreferences.OnSharedPreferenceChangeListener {

    private SharedPreferences sp;
    private Prefs.Values values;
    private KeyboardView view;
    private Vibrator vibrator;
    private AudioManager audio;
    private int page = Layouts.LETTERS;
    /** The last subtype the system gave us, to notice when the globe or the picker changes it. */
    private int lastSubtypeHash;
    /** The languages that are on, kept between openings so the keyboard can show at once. */
    private java.util.List<String> langsOn;
    private final java.util.concurrent.ExecutorService background =
            java.util.concurrent.Executors.newSingleThreadExecutor();
    /** A tab was tapped: the language Android was told about, and when (its answer may lag behind). */
    private String toldScript;
    private long toldAt;
    private Runnable pendingTell;
    private long globeAt;

    @Override public void onCreate() {
        super.onCreate();
        sp = Prefs.get(this);
        values = Prefs.load(sp);
        sp.registerOnSharedPreferenceChangeListener(this);
        vibrator = (Vibrator) getSystemService(VIBRATOR_SERVICE);
        audio = (AudioManager) getSystemService(AUDIO_SERVICE);
        Langs.turnAllOnOnce(this);
    }

    @Override public void onDestroy() {
        sp.unregisterOnSharedPreferenceChangeListener(this);
        background.shutdownNow();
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
        followSystemSubtype();
        String demo = sp.getString(Prefs.DEMO_SCRIPT, null);
        if (demo != null) {
            sp.edit().remove(Prefs.DEMO_SCRIPT).apply();
            onScript(demo);
            values = Prefs.load(sp);
        }
        if (!restarting) {
            int cls = info.inputType & InputType.TYPE_MASK_CLASS;
            boolean numbers = cls == InputType.TYPE_CLASS_NUMBER || cls == InputType.TYPE_CLASS_PHONE
                    || cls == InputType.TYPE_CLASS_DATETIME;
            page = numbers ? Layouts.MORE : Layouts.LETTERS;
        }
        if (view != null) {
            if (langsOn == null) langsOn = Langs.enabled(this);
            view.setLanguages(langsOn);
            refreshLanguagesLater();
            view.setEnterIcon(enterIconFor(info));
            view.configure(values, values.script, page);
        }
        tintNavigationBar();
    }

    /** The language chosen in the phone's keyboard list (or with the globe) becomes the keyboard's. */
    @Override protected void onCurrentInputMethodSubtypeChanged(InputMethodSubtype subtype) {
        super.onCurrentInputMethodSubtypeChanged(subtype);
        lastSubtypeHash = subtype == null ? 0 : subtype.hashCode();
        String sc = Langs.scriptOf(subtype);
        if (sc != null && toldScript != null && SystemClock.uptimeMillis() - toldAt < 1500) {
            // Android answering a tab tap: the keyboard already shows that language. An answer to an
            // earlier, quicker tap must not take the keyboard back to it.
            if (sc.equals(toldScript)) toldScript = null;
            return;
        }
        if (globeAt != 0) {
            if (values.demo) Log.i("KedemTiming", "globe-to-language ms=" + (SystemClock.uptimeMillis() - globeAt));
            if (view != null) view.markSwitch(globeAt);
            globeAt = 0;
        }
        if (sc != null && !sc.equals(values.script)) {
            page = Layouts.LETTERS;
            sp.edit().putString(Prefs.SCRIPT, sc).apply();
        }
    }

    /** Checks which languages are on without holding up the keyboard; redraws the tabs if they changed. */
    private void refreshLanguagesLater() {
        final KeyboardView v = view;
        try {
            background.execute(() -> {
                final java.util.List<String> now = Langs.enabled(KedemIme.this);
                v.post(() -> {
                    if (now.equals(langsOn)) return;
                    langsOn = now;
                    if (view != null) view.setLanguages(now);
                });
            });
        } catch (RuntimeException ignored) {
            // Shutting down.
        }
    }

    private void followSystemSubtype() {
        try {
            InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            InputMethodSubtype current = imm == null ? null : imm.getCurrentInputMethodSubtype();
            if (current == null || current.hashCode() == lastSubtypeHash) return;
            lastSubtypeHash = current.hashCode();
            String sc = Langs.scriptOf(current);
            if (sc != null && !sc.equals(values.script)) {
                values.script = sc;
                page = Layouts.LETTERS;
                sp.edit().putString(Prefs.SCRIPT, sc).apply();
            }
        } catch (RuntimeException ignored) {
            // Keep the keyboard's own choice.
        }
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

    /**
     * A tab in the toolbar: the keyboard shows that language at once, as before; Android is told
     * (it is this keyboard's subtype there) only after the new letters are on the screen.
     */
    @Override public void onScript(String script) {
        long started = SystemClock.uptimeMillis();
        page = Layouts.LETTERS;
        if (script.equals(values.script)) {
            if (view != null) view.configure(values, script, page);
        } else {
            sp.edit().putString(Prefs.SCRIPT, script).apply();
        }
        if (view != null) view.markSwitch(started);
        tellSystemAfterDraw(script);
    }

    private void tellSystemAfterDraw(final String script) {
        final KeyboardView v = view;
        if (pendingTell != null && v != null) v.removeCallbacks(pendingTell);
        toldScript = script;
        toldAt = SystemClock.uptimeMillis();
        final Runnable tell = new Runnable() {
            @Override public void run() {
                if (pendingTell != this) return;
                pendingTell = null;
                tellSystem(script);
            }
        };
        pendingTell = tell;
        if (v == null) {
            tell.run();
            return;
        }
        // The next frame draws the new language; the message after it does the slower talk with Android.
        v.postOnAnimation(() -> v.post(tell));
    }

    @SuppressWarnings("deprecation")
    private void tellSystem(String script) {
        InputMethodSubtype target = Langs.subtypeFor(this, script);
        if (target == null) return;
        try {
            if (Build.VERSION.SDK_INT >= 28) {
                switchInputMethod(Langs.imeId(this), target);
            } else {
                InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
                IBinder token = windowToken();
                if (imm != null && token != null) imm.setInputMethodAndSubtype(token, Langs.imeId(this), target);
            }
        } catch (RuntimeException ignored) {
            // The keyboard already shows the language; the system's record is a nicety.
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

    /**
     * The globe goes to the next language on the phone, exactly as in other keyboards: Android keeps
     * one list of every language of every keyboard that is on (Phoenician, Ugaritic, Hebrew, Arabic,
     * English...), and each press moves to the next one in it, all the way round.
     */
    private void globe() {
        pendingTell = null;
        toldScript = null;
        globeAt = SystemClock.uptimeMillis();
        nextKeyboard();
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
