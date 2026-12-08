/**
 * 記事ごとのテンプレート列幅のDB操作を担当するRepository
 *
 * 下書き・公開済み記事それぞれに保存された列幅を管理する。
 */
package com.app.myblogpusher.repository.Article;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.app.myblogpusher.entity.Article.ArticleTemplateColumnEntity;

public interface ArticleTemplateColumnRepository
		extends JpaRepository<ArticleTemplateColumnEntity, Long> {

	/**
	 * 下書きに保存された列幅を取得する。
	 */
	List<ArticleTemplateColumnEntity> findByUserIdAndWorkIdAndTemplateIdOrderByRowNumberAscColumnNumberAsc(
			Long userId,
			Long workId,
			Long templateId);

	/**
	 * 公開済み記事に保存された列幅を取得する。
	 */
	List<ArticleTemplateColumnEntity> findByUserIdAndArticleIdAndTemplateIdOrderByRowNumberAscColumnNumberAsc(
			Long userId,
			Long articleId,
			Long templateId);

	/**
	 * 下書きの列幅をすべて削除する。
	 */
	void deleteByUserIdAndWorkIdAndTemplateId(
			Long userId,
			Long workId,
			Long templateId);

	/**
	 * 公開済み記事の列幅をすべて削除する。
	 */
	void deleteByUserIdAndArticleIdAndTemplateId(
			Long userId,
			Long articleId,
			Long templateId);
}