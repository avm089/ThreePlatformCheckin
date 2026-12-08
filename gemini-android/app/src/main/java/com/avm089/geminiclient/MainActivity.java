package com.avm089.geminiclient;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.widget.*;
import org.json.JSONArray;
import org.json.JSONObject;
import java.net.HttpURLConnection;
import java.net.URL;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private SharedPreferences prefs;
    private EditText baseUrl, apiKey, prompt;
    private Spinner model;
    private LinearLayout messages;
    private ScrollView scroll;
    private Button send;
    private final JSONArray history = new JSONArray();
    private boolean busy = false;
    private final String[] models = {"gemini-3.6-flash","gemini-3.5-flash-thinking","gemini-3.1-pro","gemini-auto","gemini-flash-lite"};

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("gemini_settings", MODE_PRIVATE);
        getWindow().setStatusBarColor(Color.rgb(13,18,32));
        getWindow().setNavigationBarColor(Color.rgb(13,18,32));
        buildUi();
    }

    private int dp(float v) { return (int)(v * getResources().getDisplayMetrics().density + .5f); }
    private TextView text(String value, int size, int color) {
        TextView t = new TextView(this); t.setText(value); t.setTextSize(size); t.setTextColor(color); return t;
    }
    private GradientDrawableCompat bg(int color, int radius) { return new GradientDrawableCompat(color, dp(radius)); }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.rgb(13,18,32)); root.setPadding(dp(16),dp(14),dp(16),dp(12));
        setContentView(root);
        TextView title = text("Gemini AI",24,Color.WHITE); title.setTypeface(null,1); root.addView(title);
        TextView sub = text("连接你的 gemini-web2api 服务",13,0xFF9CAAC4); root.addView(sub);
        LinearLayout config = new LinearLayout(this); config.setOrientation(LinearLayout.VERTICAL);
        config.setPadding(dp(12),dp(10),dp(12),dp(10)); config.setBackground(bg(0xFF1B263B,14));
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1,-2); cp.topMargin=dp(14); root.addView(config,cp);
        baseUrl = edit("服务地址，例如 https://你的域名/v1", prefs.getString("url",""));
        apiKey = edit("API Key（与服务端 api_keys 对应）", prefs.getString("key",""));
        config.addView(baseUrl); config.addView(apiKey);
        model = new Spinner(this);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, models);
        model.setAdapter(adapter); model.setSelection(Math.max(0,adapter.getPosition(prefs.getString("model",models[0]))));
        config.addView(model);
        Button save = button("保存连接设置",0xFF334B70); config.addView(save);
        save.setOnClickListener(v -> { saveSettings(); toast("设置已保存"); });
        scroll = new ScrollView(this); scroll.setFillViewport(true);
        messages = new LinearLayout(this); messages.setOrientation(LinearLayout.VERTICAL); messages.setPadding(0,dp(12),0,dp(12));
        scroll.addView(messages);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1,0,1); sp.topMargin=dp(8); root.addView(scroll,sp);
        addMessage("助手","你好！配置服务地址和 API Key 后即可开始对话。",false);
        LinearLayout composer = new LinearLayout(this); composer.setGravity(Gravity.CENTER_VERTICAL);
        prompt = new EditText(this); prompt.setTextColor(Color.WHITE); prompt.setHintTextColor(0xFF8794AA);
        prompt.setHint("输入消息…"); prompt.setMinLines(1); prompt.setMaxLines(4);
        prompt.setBackground(bg(0xFF1B263B,18)); prompt.setPadding(dp(14),dp(10),dp(14),dp(10));
        composer.addView(prompt,new LinearLayout.LayoutParams(0,-2,1));
        send = button("发送",0xFF4263EB); LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-2,dp(48)); bp.leftMargin=dp(8); composer.addView(send,bp);
        root.addView(composer);
        send.setOnClickListener(v -> sendMessage());
    }

    private EditText edit(String hint, String value) {
        EditText e = new EditText(this); e.setSingleLine(true); e.setText(value); e.setHint(hint);
        e.setTextColor(Color.WHITE); e.setHintTextColor(0xFF8794AA); e.setPadding(dp(10),dp(6),dp(10),dp(6));
        return e;
    }
    private Button button(String label,int color) {
        Button b = new Button(this); b.setText(label); b.setTextColor(Color.WHITE); b.setAllCaps(false);
        b.setBackground(bg(color,14)); return b;
    }
    private void saveSettings() {
        prefs.edit().putString("url",baseUrl.getText().toString().trim())
          .putString("key",apiKey.getText().toString().trim())
          .putString("model",String.valueOf(model.getSelectedItem())).apply();
    }
    private void toast(String s) { Toast.makeText(this,s,Toast.LENGTH_SHORT).show(); }

    private void addMessage(String who,String body,boolean user) {
        LinearLayout card = new LinearLayout(this); card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(12),dp(10),dp(12),dp(10)); card.setBackground(bg(user?0xFF263B60:0xFF1B263B,14));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1,-2); p.bottomMargin=dp(8);
        TextView name=text(who,12,user?0xFFB8CBFF:0xFF8FA8D8); name.setTypeface(null,1); card.addView(name);
        TextView content=text(body,15,Color.WHITE); content.setTextIsSelectable(true); card.addView(content);
        messages.addView(card,p); scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN));
    }

    private void sendMessage() {
        final String question=prompt.getText().toString().trim();
        if(question.isEmpty() || busy) return;
        String endpoint=baseUrl.getText().toString().trim();
        if(endpoint.isEmpty()) { toast("请先填写服务地址"); return; }
        saveSettings();\n        final String requestKey=apiKey.getText().toString().trim();\n        final String requestModel=String.valueOf(model.getSelectedItem());\n        prompt.setText(""); addMessage("你",question,true);
        try { history.put(new JSONObject().put("role","user").put("content",question)); }
        catch(Exception ignored) {}
        busy=true; send.setEnabled(false); send.setText("请求中…");
        final TextView[] answerView = new TextView[1];
        LinearLayout card=new LinearLayout(this); card.setOrientation(LinearLayout.VERTICAL); card.setPadding(dp(12),dp(10),dp(12),dp(10)); card.setBackground(bg(0xFF1B263B,14));
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2); p.bottomMargin=dp(8);
        card.addView(text("Gemini",12,0xFF8FA8D8));
        answerView[0]=text("正在连接…",15,Color.WHITE); card.addView(answerView[0]); messages.addView(card,p);
        executor.execute(() -> {
            StringBuilder result=new StringBuilder(); String error=null;
            try {
                String url=endpoint.replaceAll("/+$","")+"/chat/completions";
                HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();
                c.setRequestMethod("POST"); c.setConnectTimeout(20000); c.setReadTimeout(180000);
                c.setDoOutput(true); c.setRequestProperty("Content-Type","application/json");
                if(!requestKey.isEmpty()) c.setRequestProperty("Authorization","Bearer "+requestKey);
                JSONArray copy=new JSONArray(); for(int i=0;i<history.length();i++) copy.put(history.getJSONObject(i));
                JSONObject payload=new JSONObject().put("model",requestModel)
                    .put("messages",copy).put("stream",true);
                try(OutputStream os=c.getOutputStream()) { os.write(payload.toString().getBytes(StandardCharsets.UTF_8)); }
                int status=c.getResponseCode();
                InputStream in=status>=400?c.getErrorStream():c.getInputStream();
                if(in==null) throw new IOException("HTTP "+status);
                BufferedReader reader=new BufferedReader(new InputStreamReader(in,StandardCharsets.UTF_8));
                String line;
                while((line=reader.readLine())!=null) {
                    if(!line.startsWith("data:")) continue;
                    String data=line.substring(5).trim(); if(data.isEmpty() || "[DONE]".equals(data)) continue;
                    try {
                        JSONObject chunk=new JSONObject(data);
                        JSONArray choices=chunk.optJSONArray("choices");
                        if(choices!=null && choices.length()>0) {
                            JSONObject delta=choices.getJSONObject(0).optJSONObject("delta");
                            if(delta!=null) result.append(delta.optString("content",""));
                        }
                    } catch(Exception ignored) {}
                    final String partial=result.toString();
                    runOnUiThread(() -> { answerView[0].setText(partial.isEmpty()?"正在生成…":partial); scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN)); });
                }
                reader.close(); c.disconnect();
                if(status>=400) throw new IOException("服务器返回 HTTP "+status);
                if(result.length()==0) throw new IOException("没有收到回复，请检查服务端和模型配置");
            } catch(Exception ex) { error=ex.getMessage(); }
            final String finalError=error, finalText=result.toString();
            runOnUiThread(() -> {
                if(finalError!=null) answerView[0].setText("请求失败："+finalError);
                else { answerView[0].setText(finalText); try { history.put(new JSONObject().put("role","assistant").put("content",finalText)); } catch(Exception ignored) {} }
                busy=false; send.setEnabled(true); send.setText("发送");
            });
        });
        ((InputMethodManager)getSystemService(Context.INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(prompt.getWindowToken(),0);
    }

    @Override protected void onDestroy() { super.onDestroy(); executor.shutdownNow(); }

    private static class GradientDrawableCompat extends android.graphics.drawable.GradientDrawable {
        GradientDrawableCompat(int color,float radius) { setColor(color); setCornerRadius(radius); }
    }
}
