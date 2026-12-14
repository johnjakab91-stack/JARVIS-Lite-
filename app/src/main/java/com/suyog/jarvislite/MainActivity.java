package com.suyog.jarvislite;

import android.app.Activity;
import android.os.Bundle;
import android.content.*;
import android.content.pm.PackageManager;
import android.Manifest;
import android.hardware.camera2.CameraManager;
import android.speech.RecognizerIntent;
import android.speech.tts.TextToSpeech;
import android.provider.Settings;
import android.net.Uri;
import android.widget.*;
import java.util.*;
import java.net.*;
import java.io.*;
import org.json.*;

public class MainActivity extends Activity {
    TextView output;
    EditText keyBox;
    TextToSpeech tts;
    String pendingTorch = null;
    static final int SPEECH = 10, MIC = 11, CAMERA = 12;

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(1);
        layout.setPadding(22, 28, 22, 20);

        TextView title = new TextView(this);
        title.setText("J.A.R.V.I.S LITE");
        title.setTextSize(26);
        layout.addView(title);

        output = new TextView(this);
        output.setText("जार्विस तैयार है।");
        output.setTextSize(17);
        layout.addView(output);

        keyBox = new EditText(this);
        keyBox.setSingleLine(true);
        keyBox.setHint("Groq API key डालें");
        keyBox.setInputType(129);
        layout.addView(keyBox);

        Button save = new Button(this);
        save.setText("API KEY सेव करें");
        save.setOnClickListener(v -> {
            String k = keyBox.getText().toString().trim();
            if (!k.startsWith("gsk_")) {
                say("सही Groq API key डालें।");
                return;
            }
            getPreferences(0).edit().putString("groq_key", k).apply();
            keyBox.setText("");
            say("API key सेव हो गई।");
        });
        layout.addView(save);

        Button mic = new Button(this);
        mic.setText("🎙 JARVIS से बात करें");
        mic.setOnClickListener(v -> listen());
        layout.addView(mic);

        Button access = new Button(this);
        access.setText("मोबाइल कंट्रोल अनुमति चालू करें");
        access.setOnClickListener(v ->
            startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        layout.addView(access);

        ScrollView scroll = new ScrollView(this);
        scroll.addView(layout);
        setContentView(scroll);

        tts = new TextToSpeech(this, result -> {
            if (result == TextToSpeech.SUCCESS)
                tts.setLanguage(new Locale("hi", "IN"));
        });

        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, MIC);
    }

    void listen() {
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN");
        i.putExtra(RecognizerIntent.EXTRA_PROMPT, "बोलिए");
        try { startActivityForResult(i, SPEECH); }
        catch (Exception e) { say("आवाज पहचान सेवा उपलब्ध नहीं है।"); }
    }

    @Override protected void onActivityResult(int r, int result, Intent data) {
        super.onActivityResult(r, result, data);
        if (r == SPEECH && result == RESULT_OK && data != null) {
            ArrayList<String> a = data.getStringArrayListExtra(
                    RecognizerIntent.EXTRA_RESULTS);
            if (a != null && !a.isEmpty()) {
                output.setText("आप: " + a.get(0));
                handle(a.get(0));
            }
        }
    }

    boolean has(String s, String... words) {
        for (String w : words) if (s.contains(w)) return true;
        return false;
    }

    void handle(String command) {
        String c = command.toLowerCase(Locale.ROOT);

        if (has(c, "टॉर्च चालू", "torch on", "flashlight on")) {
            torch(true); return;
        }
        if (has(c, "टॉर्च बंद", "torch off", "flashlight off")) {
            torch(false); return;
        }
        if (has(c, "बैटरी", "battery", "चार्ज कितना")) {
            Intent b = registerReceiver(null,
                    new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            int level = b == null ? -1 : b.getIntExtra("level", -1);
            int scale = b == null ? 100 : b.getIntExtra("scale", 100);
            say(level < 0 ? "बैटरी जानकारी नहीं मिली।" :
                    "बैटरी " + (level * 100 / scale) + " प्रतिशत है।");
            return;
        }
        if (has(c, "वाई फाई", "wifi", "wi-fi")) {
            openSettings(Settings.ACTION_WIFI_SETTINGS); return;
        }
        if (has(c, "ब्लूटूथ", "bluetooth")) {
            openSettings(Settings.ACTION_BLUETOOTH_SETTINGS); return;
        }
        if (has(c, "ब्राइटनेस", "brightness")) {
            openSettings(Settings.ACTION_DISPLAY_SETTINGS); return;
        }
        if (has(c, "वापस जाओ", "go back")) { nav("back"); return; }
        if (has(c, "होम स्क्रीन", "home screen")) { nav("home"); return; }
        if (has(c, "नोटिफिकेशन", "notifications")) { nav("notifications"); return; }
        if (has(c, "क्विक सेटिंग", "quick settings")) { nav("quick"); return; }
        if (has(c, "स्क्रीन पढ़ो", "read screen", "क्या लिखा है")) {
            if (JarvisAccessibilityService.instance == null)
                say("पहले मोबाइल कंट्रोल अनुमति चालू करें।");
            else say(JarvisAccessibilityService.instance.readScreen());
            return;
        }
        if (has(c, "यूट्यूब", "youtube")) {
            launch("com.google.android.youtube", "YouTube"); return;
        }
        if (has(c, "व्हाट्सएप", "whatsapp")) {
            launch("com.whatsapp", "WhatsApp"); return;
        }
        if (has(c, "क्रोम", "chrome")) {
            launch("com.android.chrome", "Chrome"); return;
        }
        if (has(c, "इंस्टाग्राम", "instagram")) {
            launch("com.instagram.android", "Instagram"); return;
        }
        if (has(c, "कॉल करो", "फोन लगाओ", "call")) {
            String number = command.replaceAll("[^0-9+]", "");
            startActivity(new Intent(Intent.ACTION_DIAL,
                    Uri.parse("tel:" + number)));
            say("डायलर खुल गया है। कॉल आप पुष्टि करके करें।");
            return;
        }
        if (has(c, "मैसेज लिखो", "व्हाट्सएप मैसेज", "whatsapp message")) {
            Intent share = new Intent(Intent.ACTION_SEND);
            share.setType("text/plain");
            share.putExtra(Intent.EXTRA_TEXT, command);
            share.setPackage("com.whatsapp");
            try {
                startActivity(share);
                say("WhatsApp में संदेश तैयार है। भेजने से पहले जाँचें।");
            } catch (Exception e) { say("WhatsApp उपलब्ध नहीं है।"); }
            return;
        }
        askAI(command);
    }

    void torch(boolean on) {
        if (checkSelfPermission(Manifest.permission.CAMERA)
                != PackageManager.PERMISSION_GRANTED) {
            pendingTorch = on ? "on" : "off";
            requestPermissions(new String[]{Manifest.permission.CAMERA}, CAMERA);
            return;
        }
        try {
            CameraManager cm = (CameraManager)getSystemService(CAMERA_SERVICE);
            cm.setTorchMode(cm.getCameraIdList()[0], on);
            say(on ? "टॉर्च चालू है।" : "टॉर्च बंद है।");
        } catch (Exception e) { say("टॉर्च उपलब्ध नहीं है।"); }
    }

    @Override public void onRequestPermissionsResult(int r, String[] p, int[] g) {
        super.onRequestPermissionsResult(r, p, g);
        if (r == CAMERA && g.length > 0 &&
                g[0] == PackageManager.PERMISSION_GRANTED && pendingTorch != null) {
            boolean on = pendingTorch.equals("on");
            pendingTorch = null;
            torch(on);
        }
    }

    void nav(String a) {
        if (JarvisAccessibilityService.instance == null) {
            say("पहले Accessibility अनुमति चालू करें।"); return;
        }
        boolean ok = JarvisAccessibilityService.instance.nav(a);
        say(ok ? "हो गया।" : "नहीं हो पाया।");
    }

    void launch(String pkg, String name) {
        Intent i = getPackageManager().getLaunchIntentForPackage(pkg);
        if (i == null) { say(name + " इंस्टॉल नहीं है।"); return; }
        startActivity(i);
        say(name + " खोल रहा हूँ।");
    }

    void openSettings(String action) {
        try {
            startActivity(new Intent(action));
            say("सेटिंग्स खोल दी हैं।");
        } catch (Exception e) { say("सेटिंग्स नहीं खुलीं।"); }
    }

    void askAI(String prompt) {
        String key = getPreferences(0).getString("groq_key", "");
        if (key.isEmpty()) { say("पहले Groq API key सेव करें।"); return; }
        say("मैं सोच रहा हूँ।");
        new Thread(() -> {
            HttpURLConnection conn = null;
            try {
                conn = (HttpURLConnection)new URL(
                    "https://api.groq.com/openai/v1/chat/completions"
                ).openConnection();
                conn.setRequestMethod("POST");
                conn.setConnectTimeout(15000);
                conn.setReadTimeout(30000);
                conn.setDoOutput(true);
                conn.setRequestProperty("Authorization", "Bearer " + key);
                conn.setRequestProperty("Content-Type", "application/json");

                JSONObject body = new JSONObject();
                body.put("model", "openai/gpt-oss-20b");
                JSONArray messages = new JSONArray();
                messages.put(new JSONObject().put("role", "system").put(
                    "content", "You are JARVIS. Understand Hindi, English, Punjabi and Hinglish. Reply briefly in the user's language."));
                messages.put(new JSONObject().put("role", "user").put("content", prompt));
                body.put("messages", messages);

                try (OutputStream os = conn.getOutputStream()) {
                    os.write(body.toString().getBytes("UTF-8"));
                }
                int code = conn.getResponseCode();
                InputStream is = code < 400 ? conn.getInputStream() : conn.getErrorStream();
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buf = new byte[2048];
                int n;
                while ((n = is.read(buf)) > 0) out.write(buf, 0, n);

                JSONObject response = new JSONObject(out.toString("UTF-8"));
                String answer = code < 400
                    ? response.getJSONArray("choices").getJSONObject(0)
                        .getJSONObject("message").getString("content")
                    : "AI सेवा में त्रुटि। API key और इंटरनेट जाँचें।";

                runOnUiThread(() -> say(answer));
            } catch (Exception e) {
                runOnUiThread(() -> say("AI कनेक्शन में समस्या है।"));
            } finally {
                if (conn != null) conn.disconnect();
            }
        }).start();
    }

    void say(String text) {
        output.setText("JARVIS: " + text);
        if (tts != null) tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "jarvis");
    }

    @Override protected void onDestroy() {
        if (tts != null) { tts.stop(); tts.shutdown(); }
        super.onDestroy();
    }
}
