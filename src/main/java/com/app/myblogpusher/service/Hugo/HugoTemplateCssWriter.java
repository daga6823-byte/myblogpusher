
package com.app.myblogpusher.service.Hugo;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Map;

import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.api.errors.GitAPIException;
import org.springframework.stereotype.Service;

@Service
public class HugoTemplateCssWriter {

    /**
     * 記事専用CSSをHugoリポジトリへ保存する。
     *
     * contentPath:
     * content/reference/arad/item/coin-book.md
     *
     * 保存先:
     * static/css/reference/arad/item/coin-book.css
     *
     * 戻り値はstaticディレクトリからの相対パス。
     */
    public String save(
            Git git,
            String repoPath,
            Path contentPath,
            Map<String, String> rendered) throws IOException {

        if (git == null || repoPath == null || contentPath == null) {
            throw new IllegalArgumentException(
                    "Git・リポジトリパス・記事パスは必須です。");
        }

        if (rendered == null
                || rendered.get("css") == null
                || rendered.get("css").isBlank()) {
            throw new IllegalArgumentException(
                    "生成されたCSSがありません。");
        }

        Path repoRoot = Paths.get(repoPath).toAbsolutePath().normalize();

        Path relativeContentPath = contentPath;

        if (contentPath.isAbsolute()) {
            relativeContentPath = repoRoot.relativize(
                    contentPath.toAbsolutePath().normalize());
        }

        if (relativeContentPath.startsWith("..")
                || !relativeContentPath.toString().replace('\\', '/')
                        .startsWith("content/")) {
            throw new IllegalArgumentException(
                    "記事パスがcontentディレクトリ配下ではありません。");
        }

        String relativePath = relativeContentPath.toString()
                .replace('\\', '/');

        String cssRelativePath = "css/"
                + relativePath.substring("content/".length());

        int extensionIndex = cssRelativePath.lastIndexOf('.');

        if (extensionIndex < 0) {
            throw new IllegalArgumentException(
                    "記事ファイルの拡張子を判定できません。");
        }

        cssRelativePath = cssRelativePath.substring(0, extensionIndex)
                + ".css";

        Path cssPath = repoRoot.resolve("static")
                .resolve(cssRelativePath)
                .normalize();

        if (!cssPath.startsWith(repoRoot.resolve("static").normalize())) {
            throw new IllegalArgumentException(
                    "CSS保存先がstaticディレクトリの外です。");
        }

        Files.createDirectories(cssPath.getParent());

        Files.writeString(
                cssPath,
                rendered.get("css"),
                StandardCharsets.UTF_8);

        try {
            git.add()
                    .addFilepattern("static/" + cssRelativePath)
                    .call();
        } catch (GitAPIException e) {
            throw new IOException(
                    "記事テンプレートCSSをGitの管理対象に追加できませんでした。",
                    e);
        }

        return cssRelativePath;
    }
}
