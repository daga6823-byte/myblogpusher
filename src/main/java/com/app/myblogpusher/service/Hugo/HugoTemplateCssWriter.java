/**
 * 生成済みテンプレートCSSのHugoリポジトリへの保存を担当するサービス
 *
 * static/css/templates 配下へCSSファイルを書き込み、Gitへ追加する。
 */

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
	 * 生成済みテンプレートCSSをHugoリポジトリへ保存する。
	 */
	public void save(
			Git git,
			String repoPath,
			Map<String, String> rendered)
			throws IOException, GitAPIException {

		String css = rendered.get("css");

		if (css == null || css.isBlank()) {
			throw new IllegalStateException(
					"テンプレートCSSを生成できませんでした。");
		}

		String cssFileName = rendered.get("cssFileName");

		if (cssFileName == null || cssFileName.isBlank()) {
			throw new IllegalStateException(
					"テンプレートCSSのファイル名を取得できませんでした。");
		}

		Path cssDirectory = Paths.get(
				repoPath,
				"static",
				"css",
				"templates");

		Files.createDirectories(cssDirectory);

		Path cssPath = cssDirectory.resolve(cssFileName);

		Files.writeString(
				cssPath,
				css,
				StandardCharsets.UTF_8);

		git.add()
				.addFilepattern("static/css/templates")
				.call();
	}
}