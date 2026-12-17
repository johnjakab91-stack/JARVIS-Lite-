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
    EditText promptBox;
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
        title.setText("J.A.R.V.I.S MASTER — ANDROID + TERMUX");
        title.setTextSize(24);
        title.setPadding(0, 0, 0, 14);
        layout.addView(title);

        output = new TextView(this);
        output.setTextSize(16);
        output.setTextIsSelectable(true);
        output.setPadding(8, 12, 8, 12);
        output.setText("JARVIS तैयार है। मुझसे कुछ भी पूछिए।");
        layout.addView(output);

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
        clear.setOnClickListener(v -> confirmAction(
            "पुरानी बातचीत मिटाने की अनुमति दें?", () -> {
                chatHistory = new JSONArray();
                addSystemMessage();
                saveHistory();
                showConversation();
                say("पुरानी बातचीत मिटा दी गई है।");
            }));
        layout.addView(clear);

        Button access = new Button(this);
        access.setText("मोबाइल कंट्रोल अनुमति चालू करें");
        access.setOnClickListener(v -> confirmAction(
            "Android Accessibility Settings खोलने की अनुमति दें? वहाँ दी जाने वाली अनुमति बहुत शक्तिशाली होती है।",
            () -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))));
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
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(
                new String[]{Manifest.permission.RECORD_AUDIO}, MIC);
            say("आवाज की अनुमति दें, फिर दोबारा माइक्रोफोन दबाएँ।");
            return;
        }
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

    void confirmAction(String description, Runnable action) {
        new android.app.AlertDialog.Builder(this)
            .setTitle("JARVIS — आपकी अनुमति जरूरी है")
            .setMessage(description)
            .setPositiveButton("मंजूर करें", (dialog, which) -> action.run())
            .setNegativeButton("रद्द करें", (dialog, which) -> say("कार्रवाई रद्द कर दी गई।"))
            .setCancelable(false)
            .show();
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
            confirmAction("टॉर्च चालू करने की अनुमति दें?", () -> torch(true));
            return;
        }

        if (has(c, "टॉर्च बंद", "torch off", "flashlight off")) {
            confirmAction("टॉर्च बंद करने की अनुमति दें?", () -> torch(false));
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
            confirmAction("Wi-Fi Settings खोलने की अनुमति दें?", () -> openSettings(Settings.ACTION_WIFI_SETTINGS));
            return;
        }

        if (has(c, "ब्लूटूथ", "bluetooth")) {
            confirmAction("Bluetooth Settings खोलने की अनुमति दें?", () -> openSettings(Settings.ACTION_BLUETOOTH_SETTINGS));
            return;
        }

        if (has(c, "ब्राइटनेस", "brightness")) {
            confirmAction("Display Settings खोलने की अनुमति दें?", () -> openSettings(Settings.ACTION_DISPLAY_SETTINGS));
            return;
        }

        if (has(c, "वापस जाओ", "go back")) {
            confirmAction("Back कार्रवाई करने की अनुमति दें?", () -> nav("back"));
            return;
        }

        if (has(c, "होम स्क्रीन", "home screen")) {
            confirmAction("Home स्क्रीन खोलने की अनुमति दें?", () -> nav("home"));
            return;
        }

        if (has(c, "नोटिफिकेशन", "notifications")) {
            confirmAction("Notifications खोलने की अनुमति दें?", () -> nav("notifications"));
            return;
        }

        if (has(c, "क्विक सेटिंग", "quick settings")) {
            confirmAction("Quick Settings खोलने की अनुमति दें?", () -> nav("quick"));
            return;
        }

        if (has(c, "स्क्रीन पढ़ो", "read screen", "क्या लिखा है")) {
            if (JarvisAccessibilityService.instance == null) {
                say("पहले मोबाइल कंट्रोल अनुमति चालू करें।");
            } else {
                confirmAction("क्या JARVIS को वर्तमान स्क्रीन का टेक्स्ट पढ़ने की अनुमति देते हैं? इसमें निजी जानकारी हो सकती है।", () ->
                    say(JarvisAccessibilityService.instance.readScreen()));
            }
            return;
        }

        if (has(c, "यूट्यूब", "youtube")) {
            confirmAction("YouTube खोलने की अनुमति दें?", () -> launch("com.google.android.youtube", "YouTube"));
            return;
        }

        if (has(c, "व्हाट्सएप खोलो", "open whatsapp")) {
            confirmAction("WhatsApp खोलने की अनुमति दें?", () -> launch("com.whatsapp", "WhatsApp"));
            return;
        }

        if (has(c, "क्रोम खोलो", "open chrome")) {
            confirmAction("Chrome खोलने की अनुमति दें?", () -> launch("com.android.chrome", "Chrome"));
            return;
        }

        if (has(c, "इंस्टाग्राम खोलो", "open instagram")) {
            confirmAction("Instagram खोलने की अनुमति दें?", () -> launch("com.instagram.android", "Instagram"));
            return;
        }

        if (has(c, "कॉल करो", "फोन लगाओ", "call")) {
            String normalized = command
                .replace('०','0').replace('१','1').replace('२','2')
                .replace('३','3').replace('४','4').replace('५','5')
                .replace('६','6').replace('७','7').replace('८','8')
                .replace('९','9');
            String number = normalized.replaceAll("[^0-9+]", "");

            if (number.length() < 5) {
                say("कृपया फोन नंबर भी बताइए।");
                return;
            }

            final String dialNumber = number;
            confirmAction("इस नंबर का डायलर खोलने की अनुमति दें: " + dialNumber + "? कॉल अपने आप नहीं लगेगी।", () -> {
                startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + dialNumber)));
                say("डायलर खुल गया है। कॉल आपको खुद करनी होगी।");
            });
            return;
        }

        if (has(c, "मैसेज लिखो", "व्हाट्सएप मैसेज", "whatsapp message")) {
            Intent share = new Intent(Intent.ACTION_SEND);
            share.setType("text/plain");
            share.putExtra(Intent.EXTRA_TEXT, command);
            share.setPackage("com.whatsapp");

            confirmAction("WhatsApp में यह संदेश तैयार करने की अनुमति दें?\n\n" + command + "\n\nसंदेश अपने आप नहीं भेजा जाएगा।", () -> {
                try {
                    startActivity(share);
                    say("WhatsApp में संदेश तैयार है। भेजने से पहले जाँचें।");
                } catch (Exception e) {
                    say("WhatsApp उपलब्ध नहीं है।");
                }
            });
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

            String selectedId = null;
            for (String id : cm.getCameraIdList()) {
                android.hardware.camera2.CameraCharacteristics characteristics =
                    cm.getCameraCharacteristics(id);
                Boolean hasFlash = characteristics.get(
                    android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE);
                Integer facing = characteristics.get(
                    android.hardware.camera2.CameraCharacteristics.LENS_FACING);
                if (Boolean.TRUE.equals(hasFlash) &&
                        (facing == null || facing ==
                         android.hardware.camera2.CameraCharacteristics.LENS_FACING_BACK)) {
                    selectedId = id;
                    break;
                }
            }
            if (selectedId == null) {
                say("इस मोबाइल में पीछे वाली फ्लैश लाइट उपलब्ध नहीं है।");
                return;
            }

            cm.setTorchMode(selectedId, on);
            say(on ? "टॉर्च चालू है।" : "टॉर्च बंद है।");
        } catch (Exception e) {
            say("टॉर्च उपलब्ध नहीं है।");
        }
    }

    @Override
    public void onRequestPermissionsResult(
            int r, String[] p, int[] g) {
        super.onRequestPermissionsResult(r, p, g);

        if (r == CAMERA && pendingTorch != null) {
            if (g.length > 0 && g[0] == PackageManager.PERMISSION_GRANTED) {
                boolean on = pendingTorch.equals("on");
                pendingTorch = null;
                torch(on);
            } else {
                pendingTorch = null;
                say("टॉर्च चलाने के लिए कैमरा अनुमति जरूरी है।");
            }
        }
        if (r == MIC && (g.length == 0 ||
                g[0] != PackageManager.PERMISSION_GRANTED)) {
            say("आवाज से बात करने के लिए माइक्रोफोन अनुमति जरूरी है।");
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

    JSONObject requestChat(String endpoint, JSONObject body, String key) throws Exception {
        HttpURLConnection conn = (HttpURLConnection)new URL(endpoint).openConnection();
        try {
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(600000);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
            conn.setRequestProperty("Accept", "application/json");
            if (key != null && !key.isEmpty()) {
                conn.setRequestProperty("Authorization", "Bearer " + key);
            }
            try (OutputStream os = conn.getOutputStream()) {
                os.write(body.toString().getBytes("UTF-8"));
            }
            int code = conn.getResponseCode();
            InputStream is = code < 400 ? conn.getInputStream() : conn.getErrorStream();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            if (is != null) {
                try (InputStream stream = is) {
                    while ((n = stream.read(buf)) > 0) out.write(buf, 0, n);
                }
            }
            String raw = out.toString("UTF-8");
            if (code >= 400) throw new IOException("HTTP " + code + ": " + raw);
            return new JSONObject(raw);
        } finally {
            conn.disconnect();
        }
    }

    void askAI(String prompt) {
        if (busy) {
            say("एक जवाब तैयार हो रहा है। कृपया थोड़ा इंतजार करें।");
            return;
        }

        busy = true;
        say("JARVIS से संपर्क कर रहा हूँ।");

        new Thread(() -> {
            try {
                chatHistory.put(new JSONObject().put("role", "user").put("content", prompt));
                trimHistory();
                saveHistory();

                JSONObject body = new JSONObject();
                body.put("model", "local");
                body.put("messages", new JSONArray(chatHistory.toString()));
                body.put("max_tokens", 2048);

                // केवल अपना लोकल Termux JARVIS इस्तेमाल करें; कोई cloud/API fallback नहीं।
                JSONObject response = requestChat(
                    "http://127.0.0.1:8765/v1/chat/completions", body, "");

                JSONArray choices = response.optJSONArray("choices");
                if (choices == null || choices.length() == 0) {
                    throw new IOException("AI से खाली जवाब मिला।");
                }
                JSONObject message = choices.getJSONObject(0).getJSONObject("message");
                String answer = message.optString("content", "").trim();
                if (answer.isEmpty()) answer = "मुझे इस बार जवाब नहीं मिला। दोबारा पूछिए।";

                chatHistory.put(new JSONObject().put("role", "assistant").put("content", answer));
                trimHistory();
                saveHistory();
                final String finalAnswer = answer;
                runOnUiThread(() -> {
                    showConversation();
                    if (finalAnswer.length() > 350 || finalAnswer.contains("```")) {
                        speak("जवाब स्क्रीन पर दिखा दिया है।");
                    } else {
                        speak(finalAnswer);
                    }
                });
            } catch (Exception e) {
                runOnUiThread(() -> say("JARVIS कनेक्शन समस्या: " + e.getMessage()));
            } finally {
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
