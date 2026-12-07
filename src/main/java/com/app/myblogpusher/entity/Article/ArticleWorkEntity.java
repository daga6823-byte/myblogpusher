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


@Getter
@Setter
@Entity
@Table(name = "article_work")
public class ArticleWorkEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "work_id")
    private Long workId;

    @Column(name = "user_id", nullable = false)
    private Long userId;
    
    /** 添削・誤字チェックで使用するカテゴリーID。 */
    @Column(name = "typo_category_id")
    private Long typoCategoryId;

    /**
     * 旧カテゴリーグループID。
     * 記事のカテゴリー管理には使用しない。
     */
    @Column(name = "category_group_id")
    private Long categoryGroupId;

	/** 編集中の記事のカテゴリーPath。 */
	@Column(name = "hugo_path")
	private String hugoPath;
	
    @Column(name = "title")
    private String title;

    @Column(name = "slug")
    private String slug;
    
    @Column(name = "thumbnail_url")
    private String thumbnailUrl;

    @Column(name = "content")
    private String content;

    @Column(name = "article_id")
    private Long articleId;
    
    @Column(name = "status")
    private Integer status;
    
    @Column(name = "error_code")
    private String errorCode;
    
    @Column(name = "error_message", columnDefinition = "text")
    private String errorMessage;

    @Column(name = "error_detail", columnDefinition = "text")
    private String errorDetail;
    
    @Column(name = "create_date")
    private LocalDateTime createDate;

    @Column(name = "update_date")
    private LocalDateTime updateDate;

    @Column(name = "create_user")
    private Long createUser;

    @Column(name = "update_user")
    private Long updateUser;
    
}