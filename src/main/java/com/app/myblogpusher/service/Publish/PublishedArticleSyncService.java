/**
 * GitHub上の記事とArticleテーブルの同期を担当するサービス
 *
 * GitHubから取得した投稿済み記事をArticleテーブルへ反映し、
 * GitHubから削除された記事をDBから削除する。
 *
 * GitHub APIによる記事取得そのものはGitHubArticleServiceが担当する。
 */
package com.app.myblogpusher.service.Publish;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import com.app.myblogpusher.dto.Publish.PublishedArticleSummaryDto;
import com.app.myblogpusher.entity.UserRepositoryEntity;
import com.app.myblogpusher.entity.Article.ArticleEntity;
import com.app.myblogpusher.repository.Article.ArticleRepository;
import com.app.myblogpusher.service.ApplicationErrorLogService;
import com.app.myblogpusher.service.Article.ArticleService;
import com.app.myblogpusher.service.Github.GitHubApiService;
import com.app.myblogpusher.service.Github.GitHubArticleService;

@Service
public class PublishedArticleSyncService {

	@Autowired
	private GitHubArticleService gitHubArticleService;

	@Autowired
	private ArticleService articleService;

	@Autowired
	private ArticleRepository articleRepository;

	@Autowired
	private ApplicationErrorLogService applicationErrorLogService;

	/**
	 * GitHub上の記事をArticleテーブルへ同期する。
	 *
	 * DBに登録済みのユーザー所有記事だけをGitHubと同期する。
	 * GitHubにのみ存在する記事はDBへ追加しない。
	 * GitHubから削除された記事はDBから削除する。
	 */
	@Async
	public void syncArticles(
			UserRepositoryEntity repo,
			String cipherKey,
			Long userId) {

		try {

			// GitHubから記事のパスとSHAだけを取得
			List<GitHubApiService.GitHubMarkdownFile> files = gitHubArticleService.getPublishedArticleFiles(
					repo,
					cipherKey);

			Set<String> githubPaths = new HashSet<>();

			for (GitHubApiService.GitHubMarkdownFile file : files) {

				String hugoPath = file.path()
						.replaceFirst("^content/", "")
						.replaceFirst("\\.md$", "");

				// index.mdは通常記事ではないため、Article同期対象から除外する。
				// githubPathsにも追加しないことで、既存のArticleレコードも削除対象にする。
				if (hugoPath.equals("index") || hugoPath.endsWith("/index")) {
					continue;
				}

				githubPaths.add(hugoPath);

				ArticleEntity existing = articleRepository.findByUserIdAndHugoPath(
						userId,
						hugoPath).orElse(null);

				// DBに登録済みの、このユーザー所有の記事だけを同期する
				if (existing == null) {
					continue;
				}
				boolean needsSync = !Objects.equals(
						existing.getGithubSha(),
						file.sha());

				if (!needsSync) {
					continue;
				}

				PublishedArticleSummaryDto summary = gitHubArticleService.getPublishedArticleSummary(
						repo,
						cipherKey,
						file.path());

				if (summary == null) {
					continue;
				}

				ArticleEntity article = articleService.saveFromGitHub(
						existing.getArticleId(),
						userId,
						summary.getSlug(),
						summary.getHugoPath(),
						summary.getTitle(),
						summary.getContent(),
						summary.getUpdateDate(),
						summary.getThumbnailUrl());

				// 本文の同期に成功した場合だけ同期情報を更新
				article.setGithubSha(file.sha());
				article.setSyncDate(LocalDateTime.now());

				articleRepository.save(article);
			}

			// GitHubから削除された記事をDBから削除
			List<ArticleEntity> dbArticles = articleRepository.findByUserId(userId);

			for (ArticleEntity dbArticle : dbArticles) {

				if (!githubPaths.contains(dbArticle.getHugoPath())) {
					articleService.deleteById(
							dbArticle.getArticleId());
				}
			}

		} catch (Exception e) {

			applicationErrorLogService.recordAsync(
					e,
					userId,
					"PublishedArticleSyncService.syncArticles");
		}
	}
}