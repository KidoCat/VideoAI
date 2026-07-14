package videocomposer.net;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

public final class QrCodeUtil {
    private QrCodeUtil() {}

    /** goqr.me (api.qrserver.com) の無料APIを使ってQRコードのPNGバイト列を取得する。 */
    public static byte[] fetchQrPng(String data, int size) throws IOException, InterruptedException {
        String encoded = URLEncoder.encode(data, StandardCharsets.UTF_8);
        String url = "https://api.qrserver.com/v1/create-qr-code/?size=" + size + "x" + size + "&data=" + encoded;
        return HttpUtil.getBytes(url);
    }
}
