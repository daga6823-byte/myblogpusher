/**
 * Hugoの記事ファイルの移動を担当するサービス
 *
 * 記事Markdownを新しいカテゴリー経路へ移動し、Gitインデックスへ反映する。
 */

package com.app.myblogpusher.service.Hugo;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.api.errors.GitAPIException;
import org.springframework.stereotype.Service;

@Service
public class HugoArticleMoveService {

	/**
	 * 既存記事のHugoファイルを新しいカテゴリー経路へ移動する。
	 *
	 * 移動元はArticleに保存されたフルパス、
	 * 移動先はカテゴリー経路とslugを結合したフルパスを受け取る。
	 */
	public void moveArticle(
			Git git,
			String repoPath,
			String oldHugoPath,
			String newHugoPath)
			throws IOException, GitAPIException {

		// 移動元と移動先が同じ場合は何もしない。
		if (oldHugoPath.equals(newHugoPath)) {
			return;
		}

		Path oldPath = Paths.get(
				repoPath,
				"content",
				oldHugoPath + ".md");

		Path newPath = Paths.get(
				repoPath,
				"content",
				newHugoPath + ".md");

		if (!Files.exists(oldPath)) {
			throw new IOException(
					"移動元の記事ファイルが存在しません: " + oldPath);
		}

		// 移動先に別の記事が存在する場合は誤上書きを防止する。
		if (Files.exists(newPath)) {
			throw new IOException(
					"移動先の記事ファイルが既に存在します: " + newPath);
		}

		Files.createDirectories(newPath.getParent());

		Files.move(oldPath, newPath);

		// Gitインデックスに移動元の削除と移動先の追加を反映する。
		git.add()
				.addFilepattern("content/" + oldHugoPath + ".md")
				.call();

		git.add()
				.addFilepattern("content/" + newHugoPath + ".md")
				.call();
	}
}