/**
 * Hugoのカテゴリー階層の_index.md生成を担当するサービス
 *
 * カテゴリーパスの階層を上から辿り、
 * _index.mdが存在しない階層だけ作成してGitへ追加する。
 */

package com.app.myblogpusher.service.Hugo;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.api.errors.GitAPIException;
import org.springframework.stereotype.Service;

import com.app.myblogpusher.entity.Article.ArticleCategory;
import com.app.myblogpusher.repository.Article.ArticleCategoryRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class HugoCategoryIndexService {

	private final ArticleCategoryRepository articleCategoryRepository;

	public void createCategoryIndexesRecursively(
			Git git,
			String repoPath,
			String categoryPath,
			Long userId)
			throws IOException, GitAPIException {

		Path currentDir = Paths.get(repoPath, "content");
		StringBuilder relativePath = new StringBuilder("content");

		for (String categoryName : categoryPath.split("/")) {

			ArticleCategory category = articleCategoryRepository
					.findByUserIdAndCategoryName(userId, categoryName)
					.orElseThrow();

			String slug = category.getCategoryName();

			String title = category.getDisplayName() == null
					? category.getCategoryName()
					: category.getDisplayName();

			currentDir = currentDir.resolve(slug);

			relativePath.append("/").append(slug);

			Path index = currentDir.resolve("_index.md");

			if (!Files.exists(index)) {

				currentDir.toFile().mkdirs();

				String text = "---\n" +
						"title: \"" + title + "\"\n" +
						"description: \"\"\n" +
						"---\n";

				Files.write(index, text.getBytes(StandardCharsets.UTF_8));

				git.add()
						.addFilepattern(relativePath + "/_index.md")
						.call();
			}
		}
	}
}