package dev.local.newsoul;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigInteger;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONObject;

/** Read-only public release index. No host network configuration or download/install behavior. */
final class GithubReleaseClient {
    static final String OWNER = "luoaao";
    static final String REPOSITORY = "newsoul";
    static final String API = "https://api.github.com/repos/" + OWNER + "/" + REPOSITORY + "/releases/latest";
    static final String RELEASES = "https://github.com/" + OWNER + "/" + REPOSITORY + "/releases";
    static final String ISSUES = "https://github.com/" + OWNER + "/" + REPOSITORY + "/issues";
    private static final Pattern VERSION = Pattern.compile("[0-9]{1,9}\\.[0-9]{1,9}\\.[0-9]{1,9}");
    private static final Pattern TAG = Pattern.compile("[vV]?([0-9]{1,9}\\.[0-9]{1,9}\\.[0-9]{1,9})");
    private static final Pattern ASSET = Pattern.compile(
            "https://github\\.com/" + OWNER + "/" + REPOSITORY + "/releases/download/[A-Za-z0-9._%-]{1,128}"
                    + "/[A-Za-z0-9._%-]{1,128}\\.apk");
    static final class Release {
        final String version, url;
        Release(String version, String url) { this.version = version; this.url = url; }
    }
    interface Transport { String request(String url) throws Exception; }
    static int compare(String left, String right) {
        if (!VERSION.matcher(left).matches() || !VERSION.matcher(right).matches())
            throw new IllegalArgumentException("无法识别版本号");
        String[] a = left.split("\\."), b = right.split("\\.");
        for (int i = 0; i < 3; i++) {
            int c = new BigInteger(a[i]).compareTo(new BigInteger(b[i]));
            if (c != 0) return c;
        }
        return 0;
    }
    static Release check() throws Exception {
        return check(url -> request(url, System.nanoTime() + 15_000_000_000L));
    }
    /**
     * The newest published release that actually carries an APK. A release without an APK is
     * not installable, so it is reported as missing rather than as a newer version.
     */
    static Release check(Transport transport) throws Exception {
        String raw = transport.request(API);
        JSONObject body;
        try { body = new JSONObject(raw); }
        catch (Exception malformed) { throw new IOException("发布信息格式已变化", malformed); }
        if (body.has("message") && !body.has("tag_name")) {
            String message = String.valueOf(body.opt("message"));
            if (message.contains("Not Found")) throw new IOException("发布页尚未创建");
            throw new IOException("发布信息暂时无法读取，请稍后重试");
        }
        String tag = body.optString("tag_name");
        java.util.regex.Matcher matcher = TAG.matcher(tag);
        if (!matcher.matches()) throw new IOException("发布版本号无法识别");
        String version = matcher.group(1);
        if (body.optBoolean("draft", false)) throw new IOException("发布页尚未创建");
        Release latest = null;
        JSONArray assets = body.optJSONArray("assets");
        for (int i = 0; i < (assets == null ? 0 : assets.length()); i++) {
            JSONObject asset = assets.optJSONObject(i);
            if (asset == null) continue;
            String url = asset.optString("browser_download_url");
            String name = asset.optString("name");
            if (!name.endsWith(".apk")) continue;
            // Only this repository's own download path is ever offered to the user.
            if (!ASSET.matcher(url).matches()) continue;
            Release candidate = new Release(version, url);
            if (latest == null || compare(candidate.version, latest.version) > 0) latest = candidate;
        }
        if (latest == null) throw new IOException("最新发布中没有安装包");
        return latest;
    }
    private static String request(String url, long deadline) throws IOException {
        long remaining = (deadline - System.nanoTime()) / 1_000_000;
        if (remaining <= 0 || Thread.currentThread().isInterrupted()) throw new IOException("检测超时");
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        try {
            connection.setInstanceFollowRedirects(false);
            connection.setConnectTimeout((int) Math.min(8000, remaining));
            connection.setReadTimeout((int) Math.min(8000, remaining));
            connection.setUseCaches(false);
            // github.com rejects API requests without a User-Agent.
            connection.setRequestProperty("User-Agent", "NewSoul-UpdateCheck");
            connection.setRequestProperty("Accept", "application/vnd.github+json");
            int status = connection.getResponseCode();
            if (status == 404) throw new IOException("发布页尚未创建");
            if (status == 403) throw new IOException("检测过于频繁，请稍后再试");
            if (status != 200) throw new IOException("发布页连接失败");
            try (InputStream input = connection.getInputStream(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[4096];
                int count;
                while ((count = input.read(buffer)) != -1) {
                    if (output.size() + count > 512 * 1024) throw new IOException("发布信息过大");
                    if (System.nanoTime() >= deadline || Thread.currentThread().isInterrupted()) throw new IOException("检测超时");
                    output.write(buffer, 0, count);
                }
                return new String(output.toByteArray(), StandardCharsets.UTF_8);
            }
        } finally { connection.disconnect(); }
    }
}
