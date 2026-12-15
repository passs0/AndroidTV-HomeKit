package uk.org.fancy.AndroidTvHomeKit.AndroidTv;

import android.util.Log;
import android.view.KeyEvent;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

public class KeyboardWebServer {
    public static final int PORT = 9124;
    private static final String TAG = "HomeKit:WebKeyboard";

    private final Television television;
    private ServerSocket serverSocket;
    private volatile boolean running = false;

    public KeyboardWebServer(Television television) {
        this.television = television;
    }

    public void start() {
        if (running) return;
        running = true;
        Thread t = new Thread(() -> {
            try {
                serverSocket = new ServerSocket(PORT);
                Log.i(TAG, "Web keyboard server listening on port " + PORT);
                while (running) {
                    Socket client = serverSocket.accept();
                    handleClientAsync(client);
                }
            } catch (IOException e) {
                if (running) {
                    Log.e(TAG, "Web keyboard server error", e);
                }
            }
        }, "WebKeyboardServer");
        t.setDaemon(true);
        t.start();
    }

    public void stop() {
        running = false;
        if (serverSocket != null) {
            try {
                serverSocket.close();
            } catch (IOException ignored) {
            }
        }
    }

    private void handleClientAsync(Socket client) {
        Thread t = new Thread(() -> {
            try (Socket s = client) {
                s.setSoTimeout(5000);
                InputStream in = new BufferedInputStream(s.getInputStream());
                OutputStream out = s.getOutputStream();

                String requestLine = readLine(in);
                if (requestLine == null || requestLine.isEmpty()) return;

                String[] parts = requestLine.split(" ");
                if (parts.length < 2) return;
                String method = parts[0];
                String path = parts[1];

                int contentLength = 0;
                String header;
                while ((header = readLine(in)) != null && !header.isEmpty()) {
                    int colon = header.indexOf(':');
                    if (colon > 0) {
                        String key = header.substring(0, colon).trim().toLowerCase();
                        String val = header.substring(colon + 1).trim();
                        if ("content-length".equals(key)) {
                            try {
                                contentLength = Integer.parseInt(val);
                            } catch (NumberFormatException ignored) {
                            }
                        }
                    }
                }

                String body = "";
                if (contentLength > 0 && contentLength < 65536) {
                    byte[] buf = new byte[contentLength];
                    int read = 0;
                    while (read < contentLength) {
                        int r = in.read(buf, read, contentLength - read);
                        if (r < 0) break;
                        read += r;
                    }
                    body = new String(buf, 0, read, StandardCharsets.UTF_8);
                }

                if ("GET".equalsIgnoreCase(method) && "/".equals(path)) {
                    sendResponse(out, "200 OK", "text/html; charset=utf-8", buildHtmlPage());
                } else if ("POST".equalsIgnoreCase(method) && "/type".equals(path)) {
                    Map<String, String> params = parseForm(body);
                    String text = params.get("text");
                    boolean enter = "1".equals(params.get("enter")) || "true".equals(params.get("enter"));
                    if (text != null && !text.isEmpty()) {
                        television.adb.sendText(text);
                    }
                    if (enter) {
                        television.sendKeyCode(KeyEvent.KEYCODE_ENTER);
                    }
                    sendResponse(out, "200 OK", "application/json", "{\"ok\":true}");
                } else if ("POST".equalsIgnoreCase(method) && "/key".equals(path)) {
                    Map<String, String> params = parseForm(body);
                    String codeStr = params.get("code");
                    if (codeStr != null) {
                        try {
                            int code = Integer.parseInt(codeStr);
                            television.sendKeyCode(code);
                        } catch (NumberFormatException ignored) {
                        }
                    }
                    sendResponse(out, "200 OK", "application/json", "{\"ok\":true}");
                } else {
                    sendResponse(out, "404 Not Found", "text/plain", "Not Found");
                }
            } catch (Exception e) {
                Log.w(TAG, "Client handling error: " + e.getMessage());
            }
        }, "WebKeyboardClient");
        t.setDaemon(true);
        t.start();
    }

    private static String readLine(InputStream in) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        int b;
        while ((b = in.read()) != -1) {
            if (b == '\n') break;
            if (b != '\r') baos.write(b);
        }
        if (b == -1 && baos.size() == 0) return null;
        return baos.toString("UTF-8");
    }

    private static Map<String, String> parseForm(String body) {
        Map<String, String> map = new HashMap<>();
        if (body == null || body.isEmpty()) return map;
        for (String pair : body.split("&")) {
            int eq = pair.indexOf('=');
            if (eq > 0) {
                try {
                    String k = URLDecoder.decode(pair.substring(0, eq), "UTF-8");
                    String v = URLDecoder.decode(pair.substring(eq + 1), "UTF-8");
                    map.put(k, v);
                } catch (Exception ignored) {
                }
            }
        }
        return map;
    }

    private static void sendResponse(OutputStream out, String status, String contentType, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        String headers = "HTTP/1.1 " + status + "\r\n"
            + "Content-Type: " + contentType + "\r\n"
            + "Content-Length: " + bytes.length + "\r\n"
            + "Connection: close\r\n\r\n";
        out.write(headers.getBytes(StandardCharsets.UTF_8));
        out.write(bytes);
        out.flush();
    }

    private String buildHtmlPage() {
        String tvName = television.getName();
        return "<!doctype html><html><head>"
            + "<meta charset=\"utf-8\">"
            + "<meta name=\"viewport\" content=\"width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no\">"
            + "<meta name=\"apple-mobile-web-app-capable\" content=\"yes\">"
            + "<title>" + tvName + " Keyboard</title>"
            + "<style>"
            + "*{box-sizing:border-box;font-family:-apple-system,BlinkMacSystemFont,sans-serif;}"
            + "body{margin:0;background:#111318;color:#f3f4f6;padding:20px;display:flex;flex-direction:column;min-height:100vh;}"
            + ".card{max-width:460px;width:100%;margin:auto;background:#1c1f26;border:1px solid #2d323e;border-radius:20px;padding:22px;}"
            + "h1{font-size:19px;margin:0 0 6px;font-weight:600;}"
            + "p{margin:0 0 16px;color:#9ca3af;font-size:13px;}"
            + "input[type=text]{width:100%;font-size:16px;padding:14px 16px;border-radius:12px;border:1px solid #374151;background:#0d1117;color:#fff;outline:none;}"
            + "input[type=text]:focus{border-color:#3b82f6;}"
            + ".row{display:flex;gap:10px;margin-top:12px;}"
            + "button{flex:1;padding:13px 10px;border:0;border-radius:12px;font-size:15px;font-weight:600;color:#fff;background:#2d333f;cursor:pointer;-webkit-tap-highlight-color:transparent;}"
            + "button:active{opacity:0.75;}"
            + ".primary{background:#2563eb;}"
            + ".green{background:#16a34a;}"
            + ".toggle{display:flex;align-items:center;justify-content:space-between;margin-top:14px;font-size:14px;color:#d1d5db;}"
            + ".status{margin-top:12px;font-size:12px;color:#6ee7b7;min-height:16px;text-align:center;}"
            + "</style></head><body><div class=\"card\">"
            + "<h1>" + tvName + "</h1>"
            + "<p>Focus any search box on your TV, then type or paste below.</p>"
            + "<form id=\"f\">"
            + "<input id=\"txt\" type=\"text\" placeholder=\"Type to search on TV...\" autocomplete=\"off\" autocorrect=\"off\" autocapitalize=\"off\" spellcheck=\"false\">"
            + "<div class=\"row\">"
            + "<button type=\"button\" class=\"primary\" onclick=\"sendText(false)\">Send</button>"
            + "<button type=\"submit\" class=\"green\">Send + Enter ⏎</button>"
            + "</div></form>"
            + "<label class=\"toggle\"><span>Live typing (send each letter)</span><input id=\"live\" type=\"checkbox\"></label>"
            + "<div class=\"row\">"
            + "<button type=\"button\" onclick=\"sendKey(67)\">⌫ Backspace</button>"
            + "<button type=\"button\" onclick=\"sendKey(62)\">␣ Space</button>"
            + "<button type=\"button\" onclick=\"sendKey(66)\">⏎ Enter</button>"
            + "</div>"
            + "<div class=\"row\">"
            + "<button type=\"button\" onclick=\"sendKey(4)\">← Back</button>"
            + "<button type=\"button\" onclick=\"sendKey(3)\">⌂ Home</button>"
            + "</div>"
            + "<div id=\"st\" class=\"status\"></div>"
            + "</div><script>"
            + "const txt=document.getElementById('txt'),live=document.getElementById('live'),st=document.getElementById('st');"
            + "let lastVal='';"
            + "function flash(m){st.textContent=m;setTimeout(()=>{if(st.textContent===m)st.textContent='';},1500);}"
            + "function post(u,p){return fetch(u,{method:'POST',headers:{'Content-Type':'application/x-www-form-urlencoded'},body:new URLSearchParams(p)});}"
            + "function sendText(enter){const v=txt.value;if(!v&&!enter)return;post('/type',{text:v,enter:enter?'1':'0'}).then(()=>{txt.value='';lastVal='';flash(enter?'Sent + Enter':'Sent');});}"
            + "function sendKey(c){post('/key',{code:String(c)});}"
            + "document.getElementById('f').addEventListener('submit',e=>{e.preventDefault();sendText(true);});"
            + "txt.addEventListener('input',()=>{"
            + "if(!live.checked){lastVal=txt.value;return;}"
            + "const v=txt.value;"
            + "if(v.length>lastVal.length&&v.startsWith(lastVal)){post('/type',{text:v.slice(lastVal.length),enter:'0'});}"
            + "else if(v.length<lastVal.length&&lastVal.startsWith(v)){for(let i=0;i<lastVal.length-v.length;i++)sendKey(67);}"
            + "lastVal=v;});"
            + "txt.focus();"
            + "</script></body></html>";
    }
}
