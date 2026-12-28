
package dz.mila.prevention;

import android.app.Activity;
import android.os.Bundle;
import android.content.Context;
import android.print.PrintManager;
import android.print.PrintDocumentAdapter;
import android.webkit.WebView;
import android.webkit.WebSettings;
import android.webkit.WebViewClient;
import android.webkit.JavascriptInterface;

public class MainActivity extends Activity {

    private WebView webView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        webView = new WebView(this);

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);

        webView.addJavascriptInterface(
            new PrintBridge(), "AndroidPrint"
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

    @Override
    public void onBackPressed() {
        webView.evaluateJavascript("goHome()", null);
    }
}
