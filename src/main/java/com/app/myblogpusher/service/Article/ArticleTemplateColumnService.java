/**
 * 記事ごとのテンプレート列幅を管理するサービス
 *
 * 下書き・公開済み記事それぞれの列幅の取得と保存を担当する。
 */
package com.app.myblogpusher.service.Article;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.app.myblogpusher.entity.Article.ArticleTemplateColumnEntity;
import com.app.myblogpusher.repository.Article.ArticleTemplateColumnRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ArticleTemplateColumnService {

	private final ArticleTemplateColumnRepository repository;

	/**
	 * 下書きの記事専用列幅を取得する。
	 */
	@Transactional(readOnly = true)
	public List<ArticleTemplateColumnEntity> findByWorkId(
			Long userId,
			Long workId,
			Long templateId) {

		return repository
				.findByUserIdAndWorkIdAndTemplateIdOrderByRowNumberAscColumnNumberAsc(
						userId,
						workId,
						templateId);
	}

	/**
	 * 公開済み記事の記事専用列幅を取得する。
	 */
	@Transactional(readOnly = true)
	public List<ArticleTemplateColumnEntity> findByArticleId(
			Long userId,
			Long articleId,
			Long templateId) {

		return repository
				.findByUserIdAndArticleIdAndTemplateIdOrderByRowNumberAscColumnNumberAsc(
						userId,
						articleId,
						templateId);
	}

	/**
	 * 記事専用列幅を保存する。
	 *
	 * workIdとarticleIdのどちらか一方を指定する。
	 * 既存の列幅を削除してから、新しい列幅を保存する。
	 */
	@Transactional
	public void save(
			Long userId,
			Long workId,
			Long articleId,
			Long templateId,
			List<ArticleTemplateColumnEntity> columns) {

		if (userId == null || templateId == null) {
			throw new IllegalArgumentException(
					"ユーザーIDとテンプレートIDは必須です。");
		}

		if ((workId == null) == (articleId == null)) {
			throw new IllegalArgumentException(
					"workIdとarticleIdのどちらか一方を指定してください。");
		}

		if (workId != null) {
			repository.deleteByUserIdAndWorkIdAndTemplateId(
					userId,
					workId,
					templateId);
		} else {
			repository.deleteByUserIdAndArticleIdAndTemplateId(
					userId,
					articleId,
					templateId);
		}

		if (columns == null || columns.isEmpty()) {
			return;
		}

		LocalDateTime now = LocalDateTime.now();

		for (ArticleTemplateColumnEntity column : columns) {

			if (column == null
					|| column.getRowNumber() == null
					|| column.getRowNumber() < 1
					|| column.getColumnNumber() == null
					|| column.getColumnNumber() < 1
					|| column.getWidth() == null
					|| column.getWidth().compareTo(BigDecimal.ZERO) <= 0
					|| column.getWidthUnit() == null
					|| !List.of("px", "%", "rem", "em", "vw", "vh", "fr")
							.contains(column.getWidthUnit())) {
				throw new IllegalArgumentException(
						"記事専用列幅の情報が不正です。");
			}

			column.setId(null);
			column.setUserId(userId);
			column.setWorkId(workId);
			column.setArticleId(articleId);
			column.setTemplateId(templateId);

			if (column.getCreateDate() == null) {
				column.setCreateDate(now);
			}

			column.setUpdateDate(now);
		}

		repository.saveAll(columns);
	}
}