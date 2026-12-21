package com.jarvis.companion;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.ArrayAdapter;
import android.widget.AdapterView;
import android.widget.TextView;
import android.widget.Toast;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private static final int REQ_SPEECH = 41;
    private static final int REQ_AUDIO = 42;
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private SharedPreferences prefs;
    private EditText addressInput, tokenInput, messageInput;
    private TextView status, conversation;
    private Spinner languageSpinner;
    private String selectedLanguageTag = "";
    private ScrollView scroll;
    private TextToSpeech tts;
    private boolean ttsReady = false;
    private String baseUrl = "", accessToken = "";
    private static final String[] LANGUAGE_NAMES = {"Язык телефона / системный", "Русский", "English", "Тоҷикӣ", "Узбекский", "Қазақша", "Кыргызча", "中文", "العربية", "हिन्दी", "اردو", "فارسی", "Türkçe", "Deutsch", "Français", "Español", "Português", "Italiano", "日本語", "한국어", "বাংলা", "Українська", "Беларуская", "עברית", "ไทย", "Tiếng Việt", "Bahasa Indonesia", "Nederlands", "Polski", "Հայերեն", "Azərbaycan dili", "پښتو"};
    private static final String[] LANGUAGE_TAGS = {"", "ru-RU", "en-US", "tg-TJ", "uz-UZ", "kk-KZ", "ky-KG", "zh-CN", "ar-SA", "hi-IN", "ur-PK", "fa-IR", "tr-TR", "de-DE", "fr-FR", "es-ES", "pt-PT", "it-IT", "ja-JP", "ko-KR", "bn-BD", "uk-UA", "be-BY", "he-IL", "th-TH", "vi-VN", "id-ID", "nl-NL", "pl-PL", "hy-AM", "az-AZ", "ps-AF"};

    private int dp(float n) { return (int)(n * getResources().getDisplayMetrics().density + 0.5f); }
    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l;
    }
    private TextView label(String s, int size, boolean bold) {
        TextView t = new TextView(this); t.setText(s); t.setTextSize(size);
        t.setTextColor(Color.rgb(231,238,248));
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return t;
    }
    private EditText field(String hint) {
        EditText e = new EditText(this); e.setSingleLine(true); e.setTextColor(Color.WHITE);
        e.setHintTextColor(Color.rgb(155,170,190)); e.setHint(hint);
        e.setPadding(dp(12), dp(8), dp(12), dp(8));
        e.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.rgb(80,150,210)));
        return e;
    }
    private Button button(String title) {
        Button b = new Button(this); b.setText(title); b.setAllCaps(false);
        b.setTextColor(Color.WHITE); b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.rgb(27,104,158)));
        return b;
    }
    private void gap(LinearLayout box, int h) {
        View v = new View(this); box.addView(v, new LinearLayout.LayoutParams(1, dp(h)));
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.rgb(5,15,29));
        getWindow().setNavigationBarColor(Color.rgb(5,15,29));
        getWindow().getDecorView().setSystemUiVisibility(0);
        prefs = getSharedPreferences("jarvis_settings", MODE_PRIVATE);
        tts = new TextToSpeech(this, result -> {
            if (result == TextToSpeech.SUCCESS) applyTtsLanguage();
        });
        buildUi();
        addressInput.setText(prefs.getString("address", "http://192.168.1.100:8765"));
        tokenInput.setText(prefs.getString("token", ""));
        addMessage("JARVIS", "Мобильный помощник готов. Подключи телефон к JARVIS на компьютере через одну Wi-Fi сеть.");
    }

    private void buildUi() {
        LinearLayout root = column(); root.setBackgroundColor(Color.rgb(5,15,29)); root.setPadding(dp(16),dp(14),dp(16),dp(12));
        setContentView(root);
        TextView title = label("J A R V I S   /   A N D R O I D", 22, true);
        title.setTextColor(Color.rgb(80,195,240)); title.setGravity(Gravity.CENTER);
        root.addView(title, new LinearLayout.LayoutParams(-1, dp(48)));
        root.addView(label("ЯЗЫК РАСПОЗНАВАНИЯ И ОЗВУЧИВАНИЯ", 12, true));
        languageSpinner = new Spinner(this);
        ArrayAdapter<String> languageAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, LANGUAGE_NAMES);
        languageAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        languageSpinner.setAdapter(languageAdapter);
        root.addView(languageSpinner, new LinearLayout.LayoutParams(-1, dp(48)));
        languageSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                selectedLanguageTag = LANGUAGE_TAGS[position];
                applyTtsLanguage();
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });
        status = label("● НЕ ПОДКЛЮЧЁН", 13, true); status.setTextColor(Color.rgb(255,190,90)); root.addView(status);
        gap(root,8);
        addressInput = field("Адрес JARVIS на ПК"); root.addView(addressInput, new LinearLayout.LayoutParams(-1, dp(52)));
        tokenInput = field("Код доступа JARVIS"); root.addView(tokenInput, new LinearLayout.LayoutParams(-1, dp(52)));
        Button connect = button("ПОДКЛЮЧИТЬСЯ"); root.addView(connect, new LinearLayout.LayoutParams(-1, dp(50)));
        connect.setOnClickListener(v -> connect());
        gap(root,10);
        scroll = new ScrollView(this); scroll.setFillViewport(true);
        conversation = label("", 16, false); conversation.setGravity(Gravity.BOTTOM);
        conversation.setPadding(dp(12),dp(12),dp(12),dp(12));
        conversation.setBackgroundColor(Color.rgb(15,35,56));
        scroll.addView(conversation);
        LinearLayout.LayoutParams chatParams = new LinearLayout.LayoutParams(-1,0,1f);
        root.addView(scroll, chatParams);
        gap(root,8);
        LinearLayout row = new LinearLayout(this); row.setGravity(Gravity.CENTER_VERTICAL);
        messageInput = field("Напиши или скажи JARVIS...");
        messageInput.setSingleLine(true); messageInput.setImeOptions(EditorInfo.IME_ACTION_SEND);
        row.addView(messageInput, new LinearLayout.LayoutParams(0,dp(54),1f));
        Button mic = button("🎙"); row.addView(mic, new LinearLayout.LayoutParams(dp(62),dp(54)));
        Button send = button("➤"); row.addView(send, new LinearLayout.LayoutParams(dp(62),dp(54)));
        root.addView(row);
        send.setOnClickListener(v -> sendMessage());
        messageInput.setOnEditorActionListener((v, action, event) -> { if(action==EditorInfo.IME_ACTION_SEND){sendMessage();return true;} return false; });
        mic.setOnClickListener(v -> startVoice());
    }

    private void connect() {
        String a = addressInput.getText().toString().trim().replaceAll("/+$","");
        String t = tokenInput.getText().toString().trim();
        if (!(a.startsWith("http://") || a.startsWith("https://")) || t.isEmpty()) {
            Toast.makeText(this,"Укажи адрес и код доступа из JARVIS на ПК",Toast.LENGTH_LONG).show(); return;
        }
        baseUrl=a; accessToken=t;
        prefs.edit().putString("address",a).putString("token",t).apply();
        status.setText("● ПРОВЕРКА СОЕДИНЕНИЯ…"); status.setTextColor(Color.YELLOW);
        io.execute(() -> {
            HttpURLConnection c=null;
            try {
                c=(HttpURLConnection)new URL(baseUrl+"/api/history").openConnection();
                c.setConnectTimeout(5000); c.setReadTimeout(5000); c.setRequestProperty("X-Jarvis-Token",accessToken);
                int code=c.getResponseCode();
                runOnUiThread(() -> {
                    if(code==200){status.setText("● ПОДКЛЮЧЕНО К JARVIS НА ПК");status.setTextColor(Color.rgb(80,220,150));addMessage("JARVIS","Соединение установлено. Можешь отправлять сообщения голосом или текстом.");}
                    else {status.setText("● ОШИБКА ДОСТУПА ("+code+")");status.setTextColor(Color.RED);}
                });
            } catch(Exception ex) {
                runOnUiThread(() -> {status.setText("● НЕТ СВЯЗИ С ПК");status.setTextColor(Color.RED);addMessage("СИСТЕМА","Не удалось подключиться. Проверь Wi-Fi, адрес и запущенный JARVIS на компьютере.");});
            } finally {if(c!=null)c.disconnect();}
        });
    }

    private void sendMessage() {
        String msg=messageInput.getText().toString().trim();
        if(msg.isEmpty()) return;
        if(baseUrl.isEmpty() || accessToken.isEmpty()){Toast.makeText(this,"Сначала подключись к JARVIS на ПК",Toast.LENGTH_SHORT).show();return;}
        messageInput.setText(""); addMessage("ТЫ",msg); status.setText("● JARVIS ДУМАЕТ…");
        io.execute(() -> {
            HttpURLConnection c=null;
            try {
                c=(HttpURLConnection)new URL(baseUrl+"/api/chat").openConnection();
                c.setRequestMethod("POST"); c.setConnectTimeout(10000); c.setReadTimeout(90000);
                c.setDoOutput(true); c.setRequestProperty("Content-Type","application/json; charset=utf-8");
                c.setRequestProperty("X-Jarvis-Token",accessToken);
                byte[] body=new JSONObject().put("message",msg).toString().getBytes(StandardCharsets.UTF_8);
                c.setFixedLengthStreamingMode(body.length);
                try(OutputStream os=c.getOutputStream()){os.write(body);}
                int code=c.getResponseCode();
                InputStream is=(code>=200&&code<300)?c.getInputStream():c.getErrorStream();
                StringBuilder response=new StringBuilder();
                try(BufferedReader br=new BufferedReader(new InputStreamReader(is,StandardCharsets.UTF_8))){String line;while((line=br.readLine())!=null)response.append(line);}
                JSONObject json=new JSONObject(response.toString());
                String answer=json.optString("answer",json.optString("response",json.optString("message",response.toString())));
                runOnUiThread(() -> {addMessage("JARVIS",answer);status.setText("● ПОДКЛЮЧЕНО");status.setTextColor(Color.rgb(80,220,150));});
            } catch(Exception ex) {
                runOnUiThread(() -> {addMessage("СИСТЕМА","Ошибка связи с компьютером. Проверь, что JARVIS запущен и подключение активно.");status.setText("● ОШИБКА СВЯЗИ");status.setTextColor(Color.RED);});
            } finally {if(c!=null)c.disconnect();}
        });
    }

    private void addMessage(String who,String msg) {
        String current=conversation.getText().toString();
        conversation.setText((current.isEmpty()?"":current+"\n\n")+"["+who+"]\n"+msg);
        scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN));
        if(who.equals("JARVIS") && ttsReady) tts.speak(msg,TextToSpeech.QUEUE_FLUSH,null,"jarvis_reply");
    }

    private void applyTtsLanguage() {
        if (tts == null) return;
        Locale locale = selectedLanguageTag.isEmpty() ? Locale.getDefault() : Locale.forLanguageTag(selectedLanguageTag);
        int result = tts.setLanguage(locale);
        ttsReady = result != TextToSpeech.LANG_MISSING_DATA && result != TextToSpeech.LANG_NOT_SUPPORTED;
    }

    private void startVoice() {
        if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},REQ_AUDIO); return;
        }
        if(!SpeechRecognizer.isRecognitionAvailable(this)){Toast.makeText(this,"Распознавание речи недоступно на этом устройстве",Toast.LENGTH_LONG).show();return;}
        Intent intent=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        if (!selectedLanguageTag.isEmpty()) intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, selectedLanguageTag);
        intent.putExtra(RecognizerIntent.EXTRA_PROMPT, selectedLanguageTag.isEmpty() ? "Говори на языке телефона" : "Говори: " + LANGUAGE_NAMES[languageSpinner.getSelectedItemPosition()]);
        try{startActivityForResult(intent,REQ_SPEECH);}catch(Exception e){Toast.makeText(this,"Не удалось запустить микрофон",Toast.LENGTH_SHORT).show();}
    }

    @Override protected void onActivityResult(int requestCode,int resultCode,Intent data) {
        super.onActivityResult(requestCode,resultCode,data);
        if(requestCode==REQ_SPEECH && resultCode==RESULT_OK && data!=null){
            ArrayList<String> results=data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            if(results!=null&&!results.isEmpty()){messageInput.setText(results.get(0));sendMessage();}
        }
    }
    @Override public void onRequestPermissionsResult(int requestCode,String[] permissions,int[] grantResults) {
        super.onRequestPermissionsResult(requestCode,permissions,grantResults);
        if(requestCode==REQ_AUDIO && grantResults.length>0 && grantResults[0]==PackageManager.PERMISSION_GRANTED) startVoice();
    }
    @Override protected void onDestroy(){if(tts!=null){tts.stop();tts.shutdown();}io.shutdownNow();super.onDestroy();}
}
