/**
 * ユーザーごとの画像フォルダ一覧と作成を担当するサービス
 */
package com.app.myblogpusher.service.Image;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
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
		List<ImageFolderEntity> folders = imageFolderRepository.findByUserIdOrderByFolderPathAsc(userId);

		return buildFolderPaths(folders).values().stream()
				.sorted()
				.toList();
	}

	@Transactional(readOnly = true)
	public List<Long> findFolderIdsByPathTree(Long userId, String folderPath) {
		String normalizedPath = String.join("/", parseFolderPath(folderPath));

		List<ImageFolderEntity> folders = imageFolderRepository.findByUserIdOrderByFolderPathAsc(userId);
		Map<Long, String> paths = buildFolderPaths(folders);

		return paths.entrySet().stream()
				.filter(entry -> entry.getValue().equals(normalizedPath)
						|| entry.getValue().startsWith(normalizedPath + "/"))
				.map(Map.Entry::getKey)
				.toList();
	}

	@Transactional
	public Long ensureFolderPath(Long userId, String folderPath) {
		List<String> segments = parseFolderPath(folderPath);
		Long parentFolderId = null;
		String currentPath = "";

		for (String segment : segments) {
			currentPath = currentPath.isEmpty()
					? segment
					: currentPath + "/" + segment;

			ImageFolderEntity folder = imageFolderRepository
					.findByUserIdAndParentFolderIdAndFolderName(
							userId,
							parentFolderId,
							segment)
					.orElse(null);

			if (folder == null) {
				folder = new ImageFolderEntity();
				folder.setUserId(userId);
				folder.setParentFolderId(parentFolderId);
				folder.setFolderName(segment);
				folder.setFolderPath(currentPath);
				folder.setCreateDate(LocalDateTime.now());
				folder = imageFolderRepository.save(folder);
			} else if (!currentPath.equals(folder.getFolderPath())) {
				folder.setFolderPath(currentPath);
				folder = imageFolderRepository.save(folder);
			}

			parentFolderId = folder.getFolderId();
		}

		return parentFolderId;
	}

	@Transactional
	public void moveFolderPath(
			Long userId,
			String oldFolderPath,
			String newFolderPath) {

		String oldPath = String.join("/", parseFolderPath(oldFolderPath));
		List<String> newSegments = parseFolderPath(newFolderPath);
		String newPath = String.join("/", newSegments);

		if (oldPath.equals(newPath)) {
			throw new IllegalArgumentException(
					"変更前後のフォルダパスが同じです");
		}

		if (newPath.startsWith(oldPath + "/")) {
			throw new IllegalArgumentException(
					"フォルダを自身の配下へ移動できません");
		}

		Long sourceFolderId = findFolderIdByPath(userId, oldPath);

		String newFolderName = newSegments.get(newSegments.size() - 1);
		String newParentPath = String.join(
				"/",
				newSegments.subList(0, newSegments.size() - 1));

		Long newParentFolderId = newParentPath.isEmpty()
				? null
				: ensureFolderPath(userId, newParentPath);

		ImageFolderEntity destination = imageFolderRepository
				.findByUserIdAndParentFolderIdAndFolderName(
						userId,
						newParentFolderId,
						newFolderName)
				.orElse(null);

		if (destination != null
				&& !destination.getFolderId().equals(sourceFolderId)) {
			throw new IllegalArgumentException(
					"移動先のフォルダは既に存在します");
		}

		ImageFolderEntity source = imageFolderRepository.findById(sourceFolderId)
				.orElseThrow(() -> new IllegalArgumentException(
						"変更対象のフォルダが見つかりません"));

		source.setParentFolderId(newParentFolderId);
		source.setFolderName(newFolderName);
		imageFolderRepository.save(source);

		List<ImageFolderEntity> folders = imageFolderRepository.findByUserIdOrderByFolderPathAsc(userId);
		Map<Long, String> paths = buildFolderPaths(folders);

		for (ImageFolderEntity folder : folders) {
			String path = paths.get(folder.getFolderId());
			if (!path.equals(folder.getFolderPath())) {
				folder.setFolderPath(path);
			}
		}

		imageFolderRepository.saveAll(folders);
	}

	private Long findFolderIdByPath(Long userId, String folderPath) {
		Long parentFolderId = null;

		for (String segment : parseFolderPath(folderPath)) {
			ImageFolderEntity folder = imageFolderRepository
					.findByUserIdAndParentFolderIdAndFolderName(
							userId,
							parentFolderId,
							segment)
					.orElseThrow(() -> new IllegalArgumentException(
							"フォルダが見つかりません: " + segment));

			parentFolderId = folder.getFolderId();
		}

		return parentFolderId;
	}

	private Map<Long, String> buildFolderPaths(
			List<ImageFolderEntity> folders) {

		Map<Long, ImageFolderEntity> foldersById = new HashMap<>();
		for (ImageFolderEntity folder : folders) {
			foldersById.put(folder.getFolderId(), folder);
		}

		Map<Long, String> paths = new HashMap<>();
		for (ImageFolderEntity folder : folders) {
			resolveFolderPath(
					folder,
					foldersById,
					paths,
					new HashSet<>());
		}

		return paths;
	}

	private String resolveFolderPath(
			ImageFolderEntity folder,
			Map<Long, ImageFolderEntity> foldersById,
			Map<Long, String> paths,
			Set<Long> visiting) {

		Long folderId = folder.getFolderId();
		String existingPath = paths.get(folderId);

		if (existingPath != null) {
			return existingPath;
		}

		if (!visiting.add(folderId)) {
			throw new IllegalStateException("フォルダ階層に循環があります");
		}

		String folderName = folder.getFolderName();
		if (folderName == null || folderName.isBlank()) {
			throw new IllegalStateException("フォルダ名が設定されていません");
		}

		String path;
		Long parentFolderId = folder.getParentFolderId();

		if (parentFolderId == null) {
			path = folderName;
		} else {
			ImageFolderEntity parent = foldersById.get(parentFolderId);
			if (parent == null) {
				throw new IllegalStateException("親フォルダが見つかりません");
			}

			path = resolveFolderPath(
					parent,
					foldersById,
					paths,
					visiting)
					+ "/" + folderName;
		}

		if (path.length() > 255) {
			throw new IllegalArgumentException("フォルダパスが長すぎます");
		}

		visiting.remove(folderId);
		paths.put(folderId, path);
		return path;
	}

	private List<String> parseFolderPath(String folderPath) {
		if (folderPath == null || folderPath.isBlank()) {
			throw new IllegalArgumentException("フォルダパスを指定してください");
		}

		String normalizedPath = folderPath.trim().replace('\\', '/');

		if (normalizedPath.length() > 255
				|| normalizedPath.startsWith("/")
				|| normalizedPath.endsWith("/")) {
			throw new IllegalArgumentException("フォルダパスが不正です");
		}

		List<String> segments = List.of(normalizedPath.split("/", -1));
		if (segments.stream().anyMatch(segment -> segment.isBlank()
				|| ".".equals(segment)
				|| "..".equals(segment))) {
			throw new IllegalArgumentException("フォルダパスが不正です");
		}

		return segments;
	}
}