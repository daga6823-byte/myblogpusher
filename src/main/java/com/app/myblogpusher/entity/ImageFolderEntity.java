/**
 * ユーザーごとの画像フォルダを保持するエンティティ
 */
package com.app.myblogpusher.entity;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "image_folder", uniqueConstraints = @UniqueConstraint(name = "uq_image_folder_user_path", columnNames = {
		"user_id", "folder_path" }))
public class ImageFolderEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "folder_id")
	private Long folderId;

	@Column(name = "user_id", nullable = false)
	private Long userId;

	@Column(name = "folder_name", length = 255)
	private String folderName;

	@Column(name = "parent_folder_id")
	private Long parentFolderId;

	// 移行中の既存サービスとの互換用。後続の切替後に廃止する。
	@Column(name = "folder_path", nullable = false, length = 255)
	private String folderPath;

	@Column(name = "create_date", nullable = false)
	private LocalDateTime createDate;
}