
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

        webView.addJavascriptInterface(
            new PrintBridge(), "AndroidPrint"
        );

        webView.addJavascriptInterface(
            new BackupBridge(), "AndroidBackup"
        );

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String url) {
                view.evaluateJavascript(
                    "window.print = function(){ AndroidPrint.print(); };",
                    null
                );
            }
        });

        webView.loadUrl("file:///android_asset/index.html");
        setContentView(webView);
    }

    private class PrintBridge {

        @JavascriptInterface
        public void print() {
            runOnUiThread(() -> {
                PrintManager printManager =
                    (PrintManager) getSystemService(
                        Context.PRINT_SERVICE
                    );

                PrintDocumentAdapter adapter =
                    webView.createPrintDocumentAdapter(
                        "مناوبة أعوان الوقاية"
                    );

                printManager.print(
                    "طباعة جدول المناوبة",
                    adapter,
                    null
                );
            });
        }
    }

    private class BackupBridge {

        @JavascriptInterface
        public void saveBackup(String json) {
            runOnUiThread(() -> {
                backupToSave = json;

                Intent intent = new Intent(
                    Intent.ACTION_CREATE_DOCUMENT
                );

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
                Intent intent = new Intent(
                    Intent.ACTION_OPEN_DOCUMENT
                );

                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("*/*");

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

        if (resultCode != RESULT_OK || data == null) {
            return;
        }

        Uri uri = data.getData();
        if (uri == null) return;

        try {
            if (requestCode == REQUEST_SAVE) {
                OutputStream output =
                    getContentResolver().openOutputStream(uri);

                if (output != null) {
                    output.write(
                        backupToSave.getBytes(StandardCharsets.UTF_8)
                    );
                    output.close();

                    Toast.makeText(
                        this,
                        "تم حفظ النسخة الاحتياطية",
                        Toast.LENGTH_LONG
                    ).show();
                }
            }

            if (requestCode == REQUEST_OPEN) {
                InputStream input =
                    getContentResolver().openInputStream(uri);

                ByteArrayOutputStream buffer =
                    new ByteArrayOutputStream();

                byte[] bytes = new byte[4096];
                int length;

                while ((length = input.read(bytes)) != -1) {
                    buffer.write(bytes, 0, length);
                }

                input.close();

                String json = buffer.toString("UTF-8");

                webView.evaluateJavascript(
                    "if(window.importBackupFromAndroid){" +
                    "window.importBackupFromAndroid(" +
                    JSONObject.quote(json) +
                    ");}",
                    null
                );
            }

        } catch (Exception e) {
            Toast.makeText(
                this,
                "حدث خطأ: " + e.getMessage(),
                Toast.LENGTH_LONG
            ).show();
        }
    }

    @Override
    public void onBackPressed() {
        webView.evaluateJavascript(
            "if(typeof goHome==='function'){goHome();}" +
            "else if(typeof showPage==='function'){showPage('home');}" +
            "else {history.back();}",
            null
        );
    }
}
