/**
 * ユーザーごとの画像フォルダ一覧と作成を担当するサービス
 */
package com.app.myblogpusher.service.Image;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.app.myblogpusher.entity.ImageFolderEntity;
import com.app.myblogpusher.repository.ImageFolderRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ImageFolderService {

	private final ImageFolderRepository imageFolderRepository;

	@Transactional(readOnly = true)
	public List<String> findFolderPaths(Long userId) {
		return imageFolderRepository.findByUserIdOrderByFolderPathAsc(userId)
				.stream()
				.map(ImageFolderEntity::getFolderPath)
				.toList();
	}

	@Transactional
	public void ensureFolderPath(Long userId, String folderPath) {
		if (folderPath == null || folderPath.isBlank()) {
			throw new IllegalArgumentException("フォルダパスを指定してください");
		}

		String normalizedPath = folderPath.trim();

		if (normalizedPath.length() > 255
				|| normalizedPath.startsWith("/")
				|| normalizedPath.endsWith("/")
				|| normalizedPath.contains("\\")) {
			throw new IllegalArgumentException("フォルダパスが不正です");
		}

		List<String> segments = List.of(normalizedPath.split("/", -1));

		if (segments.stream().anyMatch(segment -> segment.isBlank()
				|| ".".equals(segment)
				|| "..".equals(segment))) {
			throw new IllegalArgumentException("フォルダパスが不正です");
		}

		Set<String> existingPaths = new HashSet<>(
				findFolderPaths(userId));
		List<ImageFolderEntity> foldersToSave = new ArrayList<>();
		String currentPath = "";
		LocalDateTime now = LocalDateTime.now();

		for (String segment : segments) {
			currentPath = currentPath.isEmpty()
					? segment
					: currentPath + "/" + segment;

			if (existingPaths.add(currentPath)) {
				ImageFolderEntity folder = new ImageFolderEntity();
				folder.setUserId(userId);
				folder.setFolderPath(currentPath);
				folder.setCreateDate(now);
				foldersToSave.add(folder);
			}
		}

		if (!foldersToSave.isEmpty()) {
			imageFolderRepository.saveAll(foldersToSave);
		}
	}
}