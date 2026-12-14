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
import android.view.View;
import android.widget.*;
import java.util.*;
import java.net.*;
import java.io.*;
import org.json.*;

public class MainActivity extends Activity {

    TextView output;
    EditText keyBox, promptBox;
    TextToSpeech tts;
    String pendingTorch = null;
    boolean busy = false;

    static final int SPEECH = 10, MIC = 11, CAMERA = 12;
    static final String HISTORY_KEY = "jarvis_chat_history";

    static final String SYSTEM_PROMPT =
        "You are JARVIS, a powerful, intelligent personal AI assistant. " +
        "Understand and respond in Hindi, Punjabi, English and Hinglish. " +
        "Always reply in the language used by the user. " +
        "You are an expert programmer and software engineer. " +
        "You can write, debug, explain and improve complete code in Python, Java, " +
        "JavaScript, HTML, CSS, Android, SQL, C, C++, and other languages. " +
        "When asked to build a project, provide complete working files, exact paths, " +
        "dependencies, setup commands and build instructions. " +
        "Never pretend that you executed code, accessed a device, or completed an action " +
        "unless the app actually performed it. " +
        "Explain Android and computer permission limitations honestly. " +
        "Give practical, accurate answers. Ask a question only when essential. " +
        "For coding requests, prefer complete copy-pasteable solutions over fragments. " +
        "Keep ordinary answers concise, but provide detail when the user needs it.";

    JSONArray chatHistory = new JSONArray();

    @Override
    public void onCreate(Bundle b) {
        super.onCreate(b);

        loadHistory();

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(1);
        layout.setPadding(22, 24, 22, 20);

        TextView title = new TextView(this);
        title.setText("J.A.R.V.I.S — AI ASSISTANT");
        title.setTextSize(24);
        title.setPadding(0, 0, 0, 14);
        layout.addView(title);

        output = new TextView(this);
        output.setTextSize(16);
        output.setTextIsSelectable(true);
        output.setPadding(8, 12, 8, 12);
        output.setText("JARVIS तैयार है। मुझसे कुछ भी पूछिए।");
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
            say("API key सुरक्षित सेव हो गई।");
        });
        layout.addView(save);

        promptBox = new EditText(this);
        promptBox.setHint("अपना सवाल या कोडिंग निर्देश लिखें...");
        promptBox.setMinLines(2);
        promptBox.setMaxLines(6);
        promptBox.setGravity(48);
        layout.addView(promptBox);

        Button send = new Button(this);
        send.setText("➤ JARVIS को भेजें");
        send.setOnClickListener(v -> sendText());
        layout.addView(send);

        Button mic = new Button(this);
        mic.setText("🎙 आवाज से बात करें");
        mic.setOnClickListener(v -> listen());
        layout.addView(mic);

        Button clear = new Button(this);
        clear.setText("पुरानी बातचीत मिटाएँ");
        clear.setOnClickListener(v -> {
            chatHistory = new JSONArray();
            addSystemMessage();
            saveHistory();
            showConversation();
            say("पुरानी बातचीत मिटा दी गई है।");
        });
        layout.addView(clear);

        Button access = new Button(this);
        access.setText("मोबाइल कंट्रोल अनुमति चालू करें");
        access.setOnClickListener(v ->
            startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        layout.addView(access);

        ScrollView scroll = new ScrollView(this);
        scroll.addView(layout);
        setContentView(scroll);

        tts = new TextToSpeech(this, result -> {
            if (result == TextToSpeech.SUCCESS) {
                tts.setLanguage(Locale.forLanguageTag("hi-IN"));
            }
        });

        showConversation();

        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(
                new String[]{Manifest.permission.RECORD_AUDIO}, MIC);
        }
    }

    void addSystemMessage() {
        try {
            chatHistory.put(new JSONObject()
                .put("role", "system")
                .put("content", SYSTEM_PROMPT));
        } catch (Exception ignored) {}
    }

    void loadHistory() {
        try {
            String saved = getPreferences(0)
                .getString(HISTORY_KEY, "[]");

            chatHistory = new JSONArray(saved);

            if (chatHistory.length() == 0 ||
                !"system".equals(chatHistory.getJSONObject(0).optString("role"))) {
                chatHistory = new JSONArray();
                addSystemMessage();
            }
            trimHistory();
        } catch (Exception e) {
            chatHistory = new JSONArray();
            addSystemMessage();
        }
    }

    void saveHistory() {
        getPreferences(0).edit()
            .putString(HISTORY_KEY, chatHistory.toString())
            .apply();
    }

    void trimHistory() {
        while (chatHistory.length() > 21) {
            chatHistory.remove(1);
        }
    }

    void showConversation() {
        if (output == null) return;

        StringBuilder text = new StringBuilder();
        text.append("J.A.R.V.I.S — तैयार है\n\n");

        for (int i = 1; i < chatHistory.length(); i++) {
            JSONObject item = chatHistory.optJSONObject(i);
            if (item == null) continue;

            String role = item.optString("role");
            String content = item.optString("content");

            if ("user".equals(role)) {
                text.append("आप:\n").append(content).append("\n\n");
            } else if ("assistant".equals(role)) {
                text.append("JARVIS:\n").append(content).append("\n\n");
            }
        }

        output.setText(text.toString());
    }

    void sendText() {
        String question = promptBox.getText().toString().trim();
        if (question.isEmpty()) {
            say("पहले अपना सवाल लिखिए।");
            return;
        }
        promptBox.setText("");
        handle(question);
    }

    void listen() {
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
            RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN");
        i.putExtra(RecognizerIntent.EXTRA_PROMPT, "बोलिए");

        try {
            startActivityForResult(i, SPEECH);
        } catch (Exception e) {
            say("आवाज पहचान सेवा उपलब्ध नहीं है।");
        }
    }

    @Override
    protected void onActivityResult(int r, int result, Intent data) {
        super.onActivityResult(r, result, data);

        if (r == SPEECH && result == RESULT_OK && data != null) {
            ArrayList<String> a = data.getStringArrayListExtra(
                RecognizerIntent.EXTRA_RESULTS);

            if (a != null && !a.isEmpty()) {
                handle(a.get(0));
            }
        }
    }

    boolean has(String s, String... words) {
        for (String w : words) {
            if (s.contains(w)) return true;
        }
        return false;
    }

    void handle(String command) {
        String c = command.toLowerCase(Locale.ROOT);

        if (has(c, "टॉर्च चालू", "torch on", "flashlight on")) {
            torch(true);
            return;
        }

        if (has(c, "टॉर्च बंद", "torch off", "flashlight off")) {
            torch(false);
            return;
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
            openSettings(Settings.ACTION_WIFI_SETTINGS);
            return;
        }

        if (has(c, "ब्लूटूथ", "bluetooth")) {
            openSettings(Settings.ACTION_BLUETOOTH_SETTINGS);
            return;
        }

        if (has(c, "ब्राइटनेस", "brightness")) {
            openSettings(Settings.ACTION_DISPLAY_SETTINGS);
            return;
        }

        if (has(c, "वापस जाओ", "go back")) {
            nav("back");
            return;
        }

        if (has(c, "होम स्क्रीन", "home screen")) {
            nav("home");
            return;
        }

        if (has(c, "नोटिफिकेशन", "notifications")) {
            nav("notifications");
            return;
        }

        if (has(c, "क्विक सेटिंग", "quick settings")) {
            nav("quick");
            return;
        }

        if (has(c, "स्क्रीन पढ़ो", "read screen", "क्या लिखा है")) {
            if (JarvisAccessibilityService.instance == null) {
                say("पहले मोबाइल कंट्रोल अनुमति चालू करें।");
            } else {
                say(JarvisAccessibilityService.instance.readScreen());
            }
            return;
        }

        if (has(c, "यूट्यूब", "youtube")) {
            launch("com.google.android.youtube", "YouTube");
            return;
        }

        if (has(c, "व्हाट्सएप खोलो", "open whatsapp")) {
            launch("com.whatsapp", "WhatsApp");
            return;
        }

        if (has(c, "क्रोम खोलो", "open chrome")) {
            launch("com.android.chrome", "Chrome");
            return;
        }

        if (has(c, "इंस्टाग्राम खोलो", "open instagram")) {
            launch("com.instagram.android", "Instagram");
            return;
        }

        if (has(c, "कॉल करो", "फोन लगाओ", "call")) {
            String number = command.replaceAll("[^0-9+]", "");

            if (number.length() < 5) {
                say("कृपया फोन नंबर भी बताइए।");
                return;
            }

            startActivity(new Intent(Intent.ACTION_DIAL,
                Uri.parse("tel:" + number)));
            say("डायलर खुल गया है। कॉल करने से पहले पुष्टि करें।");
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
            } catch (Exception e) {
                say("WhatsApp उपलब्ध नहीं है।");
            }
            return;
        }

        askAI(command);
    }

    void torch(boolean on) {
        if (checkSelfPermission(Manifest.permission.CAMERA)
                != PackageManager.PERMISSION_GRANTED) {
            pendingTorch = on ? "on" : "off";
            requestPermissions(
                new String[]{Manifest.permission.CAMERA}, CAMERA);
            return;
        }

        try {
            CameraManager cm =
                (CameraManager)getSystemService(CAMERA_SERVICE);

            String[] ids = cm.getCameraIdList();
            if (ids.length == 0) {
                say("कैमरा उपलब्ध नहीं है।");
                return;
            }

            cm.setTorchMode(ids[0], on);
            say(on ? "टॉर्च चालू है।" : "टॉर्च बंद है।");
        } catch (Exception e) {
            say("टॉर्च उपलब्ध नहीं है।");
        }
    }

    @Override
    public void onRequestPermissionsResult(
            int r, String[] p, int[] g) {
        super.onRequestPermissionsResult(r, p, g);

        if (r == CAMERA && g.length > 0 &&
                g[0] == PackageManager.PERMISSION_GRANTED &&
                pendingTorch != null) {
            boolean on = pendingTorch.equals("on");
            pendingTorch = null;
            torch(on);
        }
    }

    void nav(String a) {
        if (JarvisAccessibilityService.instance == null) {
            say("पहले Accessibility अनुमति चालू करें।");
            return;
        }

        boolean ok = JarvisAccessibilityService.instance.nav(a);
        say(ok ? "हो गया।" : "नहीं हो पाया।");
    }

    void launch(String pkg, String name) {
        Intent i = getPackageManager().getLaunchIntentForPackage(pkg);

        if (i == null) {
            say(name + " इंस्टॉल नहीं है या उपलब्ध नहीं है।");
            return;
        }

        startActivity(i);
        say(name + " खोल रहा हूँ।");
    }

    void openSettings(String action) {
        try {
            startActivity(new Intent(action));
            say("सेटिंग्स खोल दी हैं।");
        } catch (Exception e) {
            say("सेटिंग्स नहीं खुलीं।");
        }
    }

    void askAI(String prompt) {
        if (busy) {
            say("एक जवाब तैयार हो रहा है। कृपया थोड़ा इंतजार करें।");
            return;
        }

        String key = getPreferences(0).getString("groq_key", "");

        if (key.isEmpty()) {
            say("पहले Groq API key सेव करें।");
            return;
        }

        busy = true;
        say("मैं सोच रहा हूँ।");

        new Thread(() -> {
            HttpURLConnection conn = null;

            try {
                chatHistory.put(new JSONObject()
                    .put("role", "user")
                    .put("content", prompt));

                trimHistory();
                saveHistory();

                JSONObject body = new JSONObject();
                body.put("model", "openai/gpt-oss-20b");
                body.put("messages", new JSONArray(chatHistory.toString()));
                body.put("max_completion_tokens", 2048);

                conn = (HttpURLConnection)new URL(
                    "https://api.groq.com/openai/v1/chat/completions"
                ).openConnection();

                conn.setRequestMethod("POST");
                conn.setConnectTimeout(20000);
                conn.setReadTimeout(60000);
                conn.setDoOutput(true);

                conn.setRequestProperty(
                    "Authorization", "Bearer " + key);
                conn.setRequestProperty(
                    "Content-Type", "application/json");
                conn.setRequestProperty("Accept", "application/json");

                try (OutputStream os = conn.getOutputStream()) {
                    os.write(body.toString().getBytes("UTF-8"));
                }

                int code = conn.getResponseCode();

                InputStream is = code < 400
                    ? conn.getInputStream()
                    : conn.getErrorStream();

                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buf = new byte[4096];
                int n;

                while (is != null && (n = is.read(buf)) > 0) {
                    out.write(buf, 0, n);
                }

                String raw = out.toString("UTF-8");
                JSONObject response = new JSONObject(raw);

                if (code >= 400) {
                    JSONObject err = response.optJSONObject("error");
                    String detail = err == null
                        ? "HTTP " + code
                        : err.optString("message", "HTTP " + code);

                    runOnUiThread(() ->
                        say("Groq त्रुटि: " + detail));
                    return;
                }

                JSONArray choices = response.optJSONArray("choices");

                if (choices == null || choices.length() == 0) {
                    runOnUiThread(() ->
                        say("AI से खाली जवाब मिला। दोबारा पूछिए।"));
                    return;
                }

                JSONObject message = choices.getJSONObject(0)
                    .getJSONObject("message");

                String answer = message.optString("content", "");

                if (answer.trim().isEmpty()) {
                    answer = "मुझे इस बार जवाब नहीं मिला। दोबारा पूछिए।";
                }

                chatHistory.put(new JSONObject()
                    .put("role", "assistant")
                    .put("content", answer));

                trimHistory();
                saveHistory();

                final String finalAnswer = answer;

                runOnUiThread(() -> {
                    showConversation();

                    if (finalAnswer.length() > 350 ||
                            finalAnswer.contains("```")) {
                        speak("जवाब स्क्रीन पर दिखा दिया है।");
                    } else {
                        speak(finalAnswer);
                    }
                });

            } catch (Exception e) {
                runOnUiThread(() ->
                    say("AI कनेक्शन में समस्या है: " +
                        e.getClass().getSimpleName()));
            } finally {
                if (conn != null) conn.disconnect();

                runOnUiThread(() -> busy = false);
            }
        }).start();
    }

    void say(String text) {
        if (output != null) {
            output.setText("JARVIS:\n" + text);
        }
        speak(text);
    }

    void speak(String text) {
        if (tts != null) {
            tts.speak(text, TextToSpeech.QUEUE_FLUSH,
                null, "jarvis");
        }
    }

    @Override
    protected void onDestroy() {
        if (tts != null) {
            tts.stop();
            tts.shutdown();
        }
        super.onDestroy();
    }
}
