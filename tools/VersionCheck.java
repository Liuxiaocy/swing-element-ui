import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 版本一致性门禁（开发规范 §14.1）。
 * 断言：pom.xml 的工程版本 == README.md 引入片段的版本 == CHANGELOG.md 最新的版本标题
 * == scm tag 去掉 v 前缀；api.diff.baseline 是合法版本号且不高于工程版本（允许相等——
 * 基线跟踪「已发布到 Maven Central」的版本，发布后由人更新，发布后的常态是两者相等）。
 * 用法：java -cp out VersionCheck [仓库根目录]。不一致时退出码 1。
 */
public final class VersionCheck {
    private static final Pattern PROJECT_VERSION = Pattern.compile("^    <version>([^<]+)</version>");
    private static final Pattern SEMVER = Pattern.compile("^\\d+\\.\\d+\\.\\d+$");

    private VersionCheck() { }

    public static void main(String[] args) throws IOException {
        List<String> errors = new ArrayList<String>();
        String summary = check(args.length > 0 ? args[0] : ".", errors);
        if (!errors.isEmpty()) {
            for (String e : errors) {
                System.out.println("VERSION FAIL: " + e);
            }
            System.out.println("改版本号请用：python tools/release.py bump <版本号>");
            System.exit(1);
        }
        System.out.println("VersionCheck OK: " + summary);
    }

    /** 执行全部断言；返回成功时的摘要行，失败原因追加到 errors。 */
    static String check(String root, List<String> errors) throws IOException {
        List<String> pom = Files.readAllLines(Paths.get(root, "pom.xml"), StandardCharsets.UTF_8);
        String pomVersion = null;
        for (String line : pom) {
            if (line.contains("<dependencies>")) break;
            Matcher m = PROJECT_VERSION.matcher(line);   // 工程版本：行首恰 4 个空格
            if (m.find()) pomVersion = m.group(1).trim();
        }
        String pomAll = String.join("\n", pom);
        String tag = firstGroup(pomAll, "<tag>([^<]+)</tag>");
        String baseline = firstGroup(pomAll, "<api\\.diff\\.baseline>([^<]+)</api\\.diff\\.baseline>");

        String readmeVersion = null;
        List<String> readme = Files.readAllLines(Paths.get(root, "README.md"), StandardCharsets.UTF_8);
        for (int i = 0; i < readme.size() && readmeVersion == null; i++) {
            if (!readme.get(i).contains("<artifactId>swing-element-ui</artifactId>")) continue;
            for (int j = i + 1; j < readme.size(); j++) {
                readmeVersion = firstGroup(readme.get(j), "<version>([^<]+)</version>");
                if (readmeVersion != null) break;
            }
        }

        String changelogVersion = null;
        Pattern heading = Pattern.compile("^## \\[([^\\]]+)\\]");
        for (String line : Files.readAllLines(Paths.get(root, "CHANGELOG.md"), StandardCharsets.UTF_8)) {
            Matcher m = heading.matcher(line);
            if (!m.find()) continue;
            if ("未发布".equals(m.group(1))) continue;  // 跳过「未发布」段，取其后第一个版本标题
            changelogVersion = m.group(1);
            break;
        }

        if (pomVersion == null) {
            errors.add("pom.xml 里找不到工程版本（行首恰 4 个空格的 <version>）");
        } else if (!SEMVER.matcher(pomVersion).matches()) {
            errors.add("pom 工程版本不是 x.y.z 形式的版本号: " + pomVersion);
        }
        if (readmeVersion == null) errors.add("README.md 的 Maven 引入片段里找不到 <version>");
        if (changelogVersion == null) errors.add("CHANGELOG.md 里找不到 '## [x.y.z]' 版本标题");
        if (tag == null) errors.add("pom.xml 里找不到 <scm><tag>");
        if (pomVersion != null && readmeVersion != null && !pomVersion.equals(readmeVersion)) {
            errors.add("pom 版本 " + pomVersion + " != README 引入版本 " + readmeVersion);
        }
        if (pomVersion != null && changelogVersion != null && !pomVersion.equals(changelogVersion)) {
            errors.add("pom 版本 " + pomVersion + " != CHANGELOG 最新版本 " + changelogVersion);
        }
        if (pomVersion != null && tag != null && !tag.equals("v" + pomVersion)) {
            errors.add("pom scm tag " + tag + " != v" + pomVersion);
        }
        if (baseline == null || !SEMVER.matcher(baseline).matches()) {
            errors.add("pom api.diff.baseline 不是合法版本号: " + baseline);
        } else if (pomVersion != null && SEMVER.matcher(pomVersion).matches()
                && compareVersions(baseline, pomVersion) > 0) {
            errors.add("api.diff.baseline 不能比工程版本新（基线须是已发布的版本）: 基线 "
                    + baseline + " > 工程 " + pomVersion);
        }
        return pomVersion + " (pom = README = CHANGELOG; scm tag = " + tag
                + "; api-diff baseline = " + baseline + ")";
    }

    private static String firstGroup(String text, String regex) {
        Matcher m = Pattern.compile(regex).matcher(text);
        return m.find() ? m.group(1).trim() : null;
    }

    /** 语义化版本逐段按数字比较（不是字符串比较）：a &lt; b 返回负数、相等返回 0；缺的段按 0。 */
    static int compareVersions(String a, String b) {
        String[] as = a.split("\\.");
        String[] bs = b.split("\\.");
        for (int i = 0; i < Math.max(as.length, bs.length); i++) {
            int x = i < as.length ? Integer.parseInt(as[i]) : 0;
            int y = i < bs.length ? Integer.parseInt(bs[i]) : 0;
            if (x != y) return x < y ? -1 : 1;
        }
        return 0;
    }
}
