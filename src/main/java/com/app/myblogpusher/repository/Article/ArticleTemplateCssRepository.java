
package com.app.myblogpusher.repository.Article;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.app.myblogpusher.entity.Article.ArticleTemplateCssEntity;

public interface ArticleTemplateCssRepository
        extends JpaRepository<ArticleTemplateCssEntity, Long> {

    /**
     * 記事に紐づくCSS管理情報を取得する
     */
    Optional<ArticleTemplateCssEntity> findByUserIdAndArticleId(
            Long userId,
            Long articleId);

    /**
     * 記事に紐づくCSS管理情報を削除する
     */
    void deleteByUserIdAndArticleId(
            Long userId,
            Long articleId);
}
