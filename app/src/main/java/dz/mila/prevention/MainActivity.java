
package dz.mila.prevention;

import android.app.Activity;
import android.os.Bundle;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.print.PrintManager;
import android.print.PrintDocumentAdapter;
import android.webkit.WebView;
import android.webkit.WebSettings;
import android.webkit.WebViewClient;
import android.webkit.JavascriptInterface;
import android.widget.Toast;

import java.io.OutputStream;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

import org.json.JSONObject;

public class MainActivity extends Activity {

    private WebView webView;
    private String backupToSave = "";

    private static final int REQUEST_SAVE = 1001;
    private static final int REQUEST_OPEN = 1002;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        webView = new WebView(this);

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(true);

        webView.addJavascriptInterface(new PrintBridge(), "AndroidPrint");
        webView.addJavascriptInterface(new BackupBridge(), "AndroidBackup");

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String url) {
                view.evaluateJavascript(
                    "window.print=function(){AndroidPrint.print();};",
                    null
                );
            }
        });

        setContentView(webView);
        webView.loadUrl("file:///android_asset/index.html");
    }

    private class PrintBridge {
        @JavascriptInterface
        public void print() {
            runOnUiThread(() -> {
                PrintManager manager =
                    (PrintManager) getSystemService(Context.PRINT_SERVICE);

                PrintDocumentAdapter adapter =
                    webView.createPrintDocumentAdapter("مناوبة أعوان الوقاية");

                manager.print("طباعة جدول المناوبة", adapter, null);
            });
        }
    }

    private class BackupBridge {

        @JavascriptInterface
        public void saveBackup(String json) {
            runOnUiThread(() -> {
                backupToSave = json;

                Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("application/json");
                intent.putExtra(
                    Intent.EXTRA_TITLE,
                    "نسخة_احتياطية_أعوان_الوقاية.json"
                );

                startActivityForResult(intent, REQUEST_SAVE);
            });
        }

        @JavascriptInterface
        public void chooseBackup() {
            runOnUiThread(() -> {
                Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("*/*");
                intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);

                startActivityForResult(intent, REQUEST_OPEN);
            });
        }
    }

    @Override
    protected void onActivityResult(
        int requestCode,
        int resultCode,
        Intent data
    ) {
        super.onActivityResult(requestCode, resultCode, data);

        if (resultCode != RESULT_OK || data == null) return;

        Uri uri = data.getData();
        if (uri == null) return;

        try {
            if (requestCode == REQUEST_SAVE) {

                try (OutputStream output =
                    getContentResolver().openOutputStream(uri)) {

                    if (output == null)
                        throw new Exception("تعذر فتح ملف الحفظ");

                    output.write(backupToSave.getBytes(StandardCharsets.UTF_8));
                    output.flush();
                }

                Toast.makeText(this,
                    "تم حفظ النسخة الاحتياطية بنجاح",
                    Toast.LENGTH_LONG).show();
            }

            else if (requestCode == REQUEST_OPEN) {

                String json;

                try (InputStream input =
                    getContentResolver().openInputStream(uri);
                     ByteArrayOutputStream buffer =
                    new ByteArrayOutputStream()) {

                    if (input == null)
                        throw new Exception("تعذر قراءة الملف");

                    byte[] bytes = new byte[8192];
                    int length;

                    while ((length = input.read(bytes)) != -1) {
                        buffer.write(bytes, 0, length);
                    }

                    json = buffer.toString("UTF-8");
                }

                if (json.startsWith("\uFEFF")) {
                    json = json.substring(1);
                }

                final String backupJson = json;

                new JSONObject(backupJson);

                webView.post(() -> {
                    String js =
                        "(function(){" +
                        "if(typeof window.importBackupFromAndroid!=='function')" +
                        "return 'FUNCTION_MISSING';" +
                        "try{" +
                        "var result=window.importBackupFromAndroid(" +
                        JSONObject.quote(backupJson) +
                        ");" +
                        "return result===true ? 'SUCCESS' : 'FAILED';" +
                        "}catch(e){" +
                        "return 'ERROR:'+e.message;" +
                        "}" +
                        "})()";

                    webView.evaluateJavascript(js, result -> {

                        if (result != null && result.contains("SUCCESS")) {

                            Toast.makeText(this,
                                "تمت عملية الاسترجاع بنجاح",
                                Toast.LENGTH_LONG).show();

                        } else {

                            String message = "لم تتم عملية الاسترجاع";

                            if (result != null &&
                                result.contains("FUNCTION_MISSING")) {
                                message = "دالة الاسترجاع غير موجودة في الصفحة";
                            } else if (result != null &&
                                result.contains("ERROR")) {
                                message = "حدث خطأ أثناء قراءة النسخة";
                            }

                            Toast.makeText(this,
                                message,
                                Toast.LENGTH_LONG).show();
                        }
                    });
                });
            }

        } catch (Exception e) {
            Toast.makeText(this,
                "خطأ في النسخة الاحتياطية: " + e.getMessage(),
                Toast.LENGTH_LONG).show();
        }
    }

    @Override
    public void onBackPressed() {
        webView.evaluateJavascript(
            "if(typeof goHome==='function'){goHome();}" +
            "else if(typeof show==='function'){show('home');}" +
            "else {history.back();}",
            null
        );
    }
}
