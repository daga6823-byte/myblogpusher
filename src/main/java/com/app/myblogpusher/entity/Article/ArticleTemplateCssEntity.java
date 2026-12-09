
package com.app.myblogpusher.entity.Article;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/**
 * 公開記事ごとに生成するCSSファイルの管理情報
 *
 * CSSファイル本体はHugoリポジトリで管理し、
 * このEntityでは記事との対応関係と保存先を管理する。
 *
 * マスターテンプレートのCSSとは独立して管理する。
 */
@Getter
@Setter
@Entity
@Table(name = "article_template_css")
public class ArticleTemplateCssEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "article_id", nullable = false, unique = true)
    private Long articleId;

    @Column(name = "template_id", nullable = false)
    private Long templateId;

    /**
     * staticディレクトリからの相対パス
     * 例：css/reference/arad/item/coin-book.css
     */
    @Column(name = "css_path", nullable = false, length = 500)
    private String cssPath;

    @Column(name = "create_date")
    private LocalDateTime createDate;

    @Column(name = "update_date")
    private LocalDateTime updateDate;
}
