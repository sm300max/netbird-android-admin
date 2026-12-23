package io.github.netbirdadmin;

public class DashboardTest {
    public static void main(String[] args) throws Exception {
        String origin = Dashboard.parse("  EXAMPLE.org:443/  ");
        assert origin.equals("https://example.org");
        assert Dashboard.parse("https://localhost:8443").equals("https://localhost:8443");
        for (String invalid : new String[]{"", "http://example.org", "example.org/path", "example.org#x",
                "example.org?x", "user@example.org", "https://example.org:65536", "javascript:alert(1)",
                "https://example.org\\@other.org", "file:///etc/hosts"}) {
            try { Dashboard.parse(invalid); throw new AssertionError(invalid); }
            catch (IllegalArgumentException expected) {}
        }
        for (String path : new String[]{"/", "/oauth2/auth/local/login?req=abc", "/nb-auth?code=test", "/peer?id=a",
                "/network-routes", "/team/users", "/settings", "/peers#tab"}) {
            assert Dashboard.allows(origin,origin+path,true) : path;
        }
        for (String url : new String[]{"https://example.org.evil.test/", "http://example.org/",
                "https://example.org:444/peers", "https://example.org@evil.test/", "javascript:alert(1)",
                "data:text/html,test", "intent://example.org", "file:///etc/hosts", "content://example.org",
                origin+"/peers/%2e%2e/site",origin+"/not-dashboard",origin+"/api/peers"}) {
            assert !Dashboard.allows(origin,url,true) : url;
        }
        assert Dashboard.allows(origin,origin+"/api/download",false);
        assert !Dashboard.allows(origin,"https://other.example/download",false);
        if (args.length > 0) assert Dashboard.verify(Dashboard.parse(args[0]));
        System.out.println("OK");
    }
}
