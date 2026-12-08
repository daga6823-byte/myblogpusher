/**
 * 記事のHugoパスの生成を担当するサービス
 *
 * カテゴリーグループのカテゴリー経路とslugを結合する。
 */

package com.app.myblogpusher.service.Hugo;

import org.springframework.stereotype.Service;

import com.app.myblogpusher.repository.CategoryRelationRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class HugoArticlePathService {

	private final CategoryRelationRepository categoryRelationRepository;

	/**
	 * 記事のHugoパスを生成する
	 *
	 * 例：
	 * movie/batman/gadget/grapple-gun
	 */
	public String buildArticlePath(
			Long categoryGroupId,
			String slug) {

		String categoryPath = categoryRelationRepository
				.findByGroupId(categoryGroupId)
				.stream()
				.findFirst()
				.orElseThrow()
				.getCategoryPath();

		return categoryPath + "/" + slug;
	}
}