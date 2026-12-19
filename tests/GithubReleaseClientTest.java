package dev.local.newsoul;

import org.json.JSONArray;
import org.json.JSONObject;

public final class GithubReleaseClientTest {
    static int checks;
    static void yes(boolean ok) { checks++; if (!ok) throw new AssertionError("check " + checks); }
    interface Work { void run() throws Exception; }
    static void fail(Work work) throws Exception {
        checks++;
        try { work.run(); } catch (Exception expected) { return; }
        throw new AssertionError("expected failure " + checks);
    }
    static String apk(String version) {
        return "https://github.com/luoaao/newsoul/releases/download/v" + version + "/new-soul-" + version + ".apk";
    }
    static String release(String tag, String... urls) {
        JSONArray assets = new JSONArray();
        for (String url : urls) {
            JSONObject asset = new JSONObject().put("browser_download_url", url);
            asset.put("name", url.substring(url.lastIndexOf('/') + 1));
            assets.put(asset);
        }
        return new JSONObject().put("tag_name", tag).put("draft", false).put("assets", assets).toString();
    }
    static GithubReleaseClient.Release index(String body) throws Exception {
        return GithubReleaseClient.check(url -> {
            yes(url.equals(GithubReleaseClient.API));
            return body;
        });
    }
    public static void main(String[] args) throws Exception {
        if (args.length > 0 && "--live".equals(args[0])) {
            GithubReleaseClient.Release live = GithubReleaseClient.check();
            System.out.println("Live release: " + live.version + " " + live.url);
            return;
        }
        yes(GithubReleaseClient.compare("1.10.0", "1.9.99") > 0);
        yes(GithubReleaseClient.compare("2.0.0", "1.999.999") > 0);
        yes(GithubReleaseClient.compare("1.0.0", "1.0.0") == 0);
        yes(GithubReleaseClient.compare("1.0.1", "1.0.0") > 0);
        fail(() -> GithubReleaseClient.compare("1.2.3-beta", "1.2.3"));
        fail(() -> GithubReleaseClient.compare("1.2", "1.2.3"));
        fail(() -> GithubReleaseClient.compare("9999999999.1.1", "1.2.3"));

        // The tag carries the release identity; the v prefix is optional.
        yes(index(release("v1.0.0", apk("1.0.0"))).version.equals("1.0.0"));
        yes(index(release("1.0.0", apk("1.0.0"))).version.equals("1.0.0"));
        yes(index(release("v1.2.3", apk("1.2.3"))).url.equals(apk("1.2.3")));

        // Only an .apk asset on this repository's own download path is ever offered.
        fail(() -> index(release("v1.0.0")));
        fail(() -> index(release("v1.0.0", "https://github.com/luoaao/newsoul/releases/download/v1.0.0/new-soul-1.0.0.zip")));
        fail(() -> index(release("v1.0.0", "https://evil.example/new-soul-1.0.0.apk")));
        fail(() -> index(release("v1.0.0", "https://github.com/other/repo/releases/download/v1.0.0/new-soul-1.0.0.apk")));
        fail(() -> index(release("v1.0.0", "http://github.com/luoaao/newsoul/releases/download/v1.0.0/new-soul-1.0.0.apk")));
        fail(() -> index(release("v1.0.0", "https://github.com/luoaao/newsoul/releases/download/v1.0.0/../evil.apk")));

        // Draft and unpublished states are reported as "not created", not as a version.
        fail(() -> index(new JSONObject().put("message", "Not Found").toString()));
        fail(() -> index(new JSONObject().put("tag_name", "v1.0.0").put("draft", true)
                .put("assets", new JSONArray()).toString()));
        fail(() -> index(new JSONObject().put("message", "API rate limit exceeded").toString()));
        fail(() -> index("not-json"));
        fail(() -> index(release("latest", apk("1.0.0"))));

        // A stray blank asset entry must not crash the scan.
        JSONArray mixed = new JSONArray().put(JSONObject.NULL).put(new JSONObject()
                .put("name", "new-soul-1.0.0.apk").put("browser_download_url", apk("1.0.0")));
        yes(index(new JSONObject().put("tag_name", "v1.0.0").put("draft", false)
                .put("assets", mixed).toString()).version.equals("1.0.0"));

        // Transport failures surface unchanged so the UI can show the real reason.
        fail(() -> GithubReleaseClient.check(url -> { throw new java.io.IOException("发布页尚未创建"); }));
        System.out.println("GithubReleaseClient: " + checks + " offline checks passed");
    }
}
