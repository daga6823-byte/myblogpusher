/**
 * 投稿済み記事の登録・更新を担当するサービス
 *
 * ArticleエンティティのCRUDのみを担当する。
 * 投稿フローの制御はArticlePublishServiceが行う。
 */
package com.app.myblogpusher.service.Article;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.app.myblogpusher.entity.Article.ArticleEntity;
import com.app.myblogpusher.entity.Article.ArticleWorkEntity;
import com.app.myblogpusher.enums.ArticleStatus;
import com.app.myblogpusher.repository.Article.ArticleRepository;
import com.app.myblogpusher.service.ApplicationErrorLogService;

@Service
public class ArticleService {

	@Autowired
	private ArticleRepository articleRepository;

	@Autowired
	private ArticleWorkService articleWorkService;

	@Autowired
	private ArticleTemplateCellService articleTemplateCellService;

	@Autowired
	private ArticleTemplateService articleTemplateService;
	
	@Autowired
	private ApplicationErrorLogService applicationErrorLogService;

	@Autowired
	private ArticleTemplateCssService articleTemplateCssService;

	/**
	 * GitHub投稿成功後のArticle更新とArticleWork削除を
	 * 1つのDBトランザクションで完了させる。
	 *
	 * 同一ユーザー・同一slugのArticleが複数存在する場合は、
	 * 投稿対象カテゴリーと異なるArticleを重複データとして削除し、
	 * 投稿対象カテゴリーのArticleを更新する。
	 */
	@Transactional
public ArticleEntity completePublish(
        ArticleWorkEntity work,
        String slug,
        String thumbnailUrl,
        String cssPath) {

    // 投稿処理中(status=1)の記事だけDB更新を許可する。
    // status=0はまだ投稿処理に入っておらず、
    // status=2は投稿エラー中のため、ここでは処理しない。
    // ログインユーザー本人の記事に限定して取得する。
    ArticleWorkEntity currentWork = articleWorkService.findById(
            work.getWorkId(),
            work.getUserId());

    if (currentWork.getStatus() == null
            || currentWork.getStatus() != 1) {

        throw new IllegalStateException(
                "投稿中ではないArticleWorkです。workId="
                        + currentWork.getWorkId()
                        + ", status="
                        + currentWork.getStatus());
    }

    // ArticleWork.articleIdがある場合は、元の記事を直接特定する。
    // カテゴリーやslugを変更していても、元の記事を更新できる。
    ArticleEntity targetArticle = null;

    if (currentWork.getArticleId() != null) {
        targetArticle = articleRepository.findById(
                currentWork.getArticleId())
                .orElseThrow(() -> new IllegalStateException(
                        "更新対象のArticleが存在しません。articleId="
                                + currentWork.getArticleId()));

        // 別ユーザーの記事を更新しないよう所有者を確認する。
        if (!currentWork.getUserId().equals(targetArticle.getUserId())) {
            throw new IllegalStateException(
                    "Articleの所有者が一致しません。articleId="
                            + targetArticle.getArticleId());
        }
    }

    // 対象カテゴリーの記事が存在しない場合は新規作成する。
    if (targetArticle == null) {
        targetArticle = createFromWork(
                currentWork,
                slug,
                thumbnailUrl);
    } else {
        targetArticle = updateFromWork(
                targetArticle,
                currentWork,
                slug,
                thumbnailUrl);
    }

    targetArticle.setStatus(ArticleStatus.PUBLISHED);
    targetArticle = articleRepository.save(targetArticle);

    // 記事用テンプレート全体設定を公開済みArticleへ引き継ぐ。
    try {
        articleTemplateService.transferWorkTemplateToArticle(
                currentWork.getUserId(),
                currentWork.getWorkId(),
                targetArticle.getArticleId());
    } catch (Exception e) {
        applicationErrorLogService.recordAsync(
                new IllegalStateException(
                        "記事テンプレート全体設定の移行失敗"
                                + " userId=" + currentWork.getUserId()
                                + ", workId=" + currentWork.getWorkId()
                                + ", articleId=" + targetArticle.getArticleId(),
                        e),
                currentWork.getUserId(),
                "ArticleService.completePublish.transferWorkTemplateToArticle");
        throw e;
    }

    try {
        articleTemplateCellService.transferWorkCellsToArticle(
                currentWork.getUserId(),
                currentWork.getWorkId(),
                targetArticle.getArticleId());
    } catch (Exception e) {
        applicationErrorLogService.recordAsync(
                new IllegalStateException(
                        "記事テンプレートセル情報の移行失敗"
                                + " userId=" + currentWork.getUserId()
                                + ", workId=" + currentWork.getWorkId()
                                + ", articleId=" + targetArticle.getArticleId(),
                        e),
                currentWork.getUserId(),
                "ArticleService.completePublish.transferWorkCellsToArticle");
        throw e;
    }

    if (cssPath != null) {
        articleTemplateCssService.save(
                currentWork.getUserId(),
                targetArticle.getArticleId(),
                targetArticle.getTemplateId(),
                cssPath);
    }

    // テンプレート情報の引き継ぎが成功した場合のみWorkを削除する。
    articleWorkService.delete(
            currentWork.getWorkId(),
            currentWork.getUserId());

    return targetArticle;
}

	public ArticleEntity createFromWork(
			ArticleWorkEntity work,
			String slug,
			String thumbnailUrl) {

		ArticleEntity article = new ArticleEntity();

		article.setUserId(work.getUserId());
		article.setTitle(work.getTitle());

		// 画面で編集したslugを使用
		article.setSlug(slug);

		// カテゴリー経路とslugを結合したフルパスを保存する。
		article.setHugoPath(work.getHugoPath() + "/" + slug);

		article.setContent(work.getContent());

		article.setThumbnailUrl(thumbnailUrl);

		article.setStatus(ArticleStatus.PUBLISHING);

		LocalDateTime now = LocalDateTime.now();

		article.setCreateDate(now);
		article.setPublishDate(now);

		article.setCreateUser(work.getCreateUser());
		article.setUpdateUser(work.getUpdateUser());

		return articleRepository.save(article);
	}

	/**
	 * 投稿済み記事を更新
	 */
	public ArticleEntity updateFromWork(
			ArticleEntity article,
			ArticleWorkEntity work,
			String slug,
			String thumbnailUrl) {

		article.setTitle(work.getTitle());

		// 画面で編集したslugを使用
		article.setSlug(slug);

		// カテゴリー経路とslugを結合したフルパスを保存する。
		article.setHugoPath(work.getHugoPath() + "/" + slug);

		article.setContent(work.getContent());

		article.setThumbnailUrl(thumbnailUrl);
		article.setUpdateUser(work.getUpdateUser());

		article.setStatus(ArticleStatus.PUBLISHING);

		return articleRepository.save(article);
	}

	/**
	 * GitHub同期用
	 * 既存記事なら更新、存在しなければ新規登録
	 */
	public ArticleEntity saveFromGitHub(
			Long articleId,
			Long userId,
			String slug,
			String hugoPath,
			String title,
			String content,
			LocalDateTime publishDate,
			String thumbnailUrl) {

		Optional<ArticleEntity> existing = Optional.empty();

		if (articleId != null) {
			existing = articleRepository.findByUserIdAndArticleId(
					userId,
					articleId);
		}

		ArticleEntity article = existing.orElseGet(ArticleEntity::new);

		LocalDateTime articleDate = publishDate;

		if (articleDate == null) {
			articleDate = LocalDateTime.now();
		}

		if (article.getArticleId() == null) {
			article.setUserId(userId);
			article.setCreateDate(articleDate);
			article.setCreateUser(userId);
		}

		article.setTitle(title);

		// ファイル名のみ
		article.setSlug(slug);

		// Hugo上のフルパス
		article.setHugoPath(hugoPath);

		article.setContent(content);

		// GitHubのFront Matterから取得したサムネイルURLを保存する。
		// GitHub側に画像指定がない場合は、既存の画像URLを維持する。
		if (thumbnailUrl != null && !thumbnailUrl.isBlank()) {
			article.setThumbnailUrl(thumbnailUrl);
		}

		article.setStatus(ArticleStatus.PUBLISHED);

		// GitHub記事側の日時を使用
		article.setPublishDate(articleDate);

		article.setUpdateUser(userId);

		return articleRepository.save(article);
	}

	public void updateStatus(Long articleId, ArticleStatus status) {

		ArticleEntity article = articleRepository.findById(articleId)
				.orElseThrow();

		article.setStatus(status);

		articleRepository.save(article);
	}

	/**
	 * 投稿済み記事IDから記事を取得する
	 */
	public ArticleEntity findById(Long articleId) {

		return articleRepository.findById(articleId)
				.orElseThrow();

	}

	/**
	 * Hugoパスから投稿済み記事を取得する
	 */
	public ArticleEntity findByHugoPath(
			Long userId,
			String hugoPath) {

		return articleRepository
				.findByUserIdAndHugoPath(
						userId,
						hugoPath)
				.orElse(null);
	}

	/**
	 * 公開済み記事一覧取得
	 */
	public List<ArticleEntity> findPublishedByUserId(Long userId) {

		return articleRepository.findByUserIdAndStatusOrderByUpdateDateDesc(
				userId,
				ArticleStatus.PUBLISHED);
	}

	public ArticleEntity findBySlug(Long userId, String slug) {

		return articleRepository.findByUserIdAndSlug(userId, slug)
				.orElse(null);
	}

	/**
	 * 差分があればDBから記事削除
	 */
	@Transactional
	public void deleteByUserIdAndSlug(
			Long userId,
			String slug) {

		articleRepository.deleteByUserIdAndSlug(
				userId,
				slug);
	}

	/**
	 * 投稿済み記事IDを指定して記事を削除する。
	 *
	 * GitHub同期で、GitHub上に存在しなくなった
	 * 特定のArticleだけを削除するために使用する。
	 */
	@Transactional
	public void deleteById(Long articleId) {

		articleRepository.deleteById(articleId);
	}

	/**
	 * 記事を保存する
	 */
	public ArticleEntity save(ArticleEntity article) {
		return articleRepository.save(article);
	}

}