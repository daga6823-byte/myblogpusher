/**
 * 記事ごとのテンプレート列幅を管理するエンティティ
 */
package com.app.myblogpusher.entity.Article;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "article_template_column")
public class ArticleTemplateColumnEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "work_id")
    private Long workId;

    @Column(name = "article_id")
    private Long articleId;

    @Column(name = "template_id", nullable = false)
    private Long templateId;

    @Column(name = "row_number", nullable = false)
    private Integer rowNumber;

    @Column(name = "column_number", nullable = false)
    private Integer columnNumber;

    @Column(name = "width", nullable = false)
    private BigDecimal width;

    @Column(name = "width_unit", nullable = false)
    private String widthUnit;

    @Column(name = "create_date")
    private LocalDateTime createDate;

    @Column(name = "update_date")
    private LocalDateTime updateDate;
}