/**
 * image_uploader.js
 *
 * 記事編集画面からの画像アップロード処理を担当する。
 */

import { imageState } from './image_state.js';
import { loadImageFolders } from './image_folders.js';
import { loadImageList } from './image_gallery.js';

document.getElementById('imageUploadButton').addEventListener(
	'click',
	function() {

		const fileInput =
			document.getElementById('imageFileInput');

		const status =
			document.getElementById('imageUploadStatus');

		const folderPathInput =
			document.getElementById('imageFolderPathInput');

		if (!folderPathInput) {
			status.textContent = '保存先フォルダ欄を取得できませんでした';
			return;
		}

		const folderName =
			folderPathInput.value.trim();

		// 編集画面のカテゴリー選択がある場合だけ取得する。
		const categorySelect =
			document.getElementById('categorySelect');

		const categoryId =
			categorySelect ? categorySelect.value : '';

		if (!fileInput.files.length) {

			alert('画像ファイルを選択してください');
			return;
		}

		const outputFormatSelect =
			document.getElementById('imageOutputFormat');

		if (!outputFormatSelect) {
			status.textContent = '変換後の形式を取得できませんでした';
			return;
		}

		const formData = new FormData();

		for (const file of fileInput.files) {
			formData.append('files', file);
		}

		formData.append('outputFormat', outputFormatSelect.value);

		if (categoryId && categoryId !== '__new__') {

			formData.append(
				'categoryId',
				categoryId);
		}

		if (folderName) {
			formData.append(
				'folderName',
				folderName);
		}

		// CSRFトークンを追加する。
		const csrfCookie = document.cookie
			.split(';')
			.map(cookie => cookie.trim())
			.find(cookie => cookie.startsWith('XSRF-TOKEN='));

		const csrfToken = csrfCookie
			? decodeURIComponent(
				csrfCookie.substring('XSRF-TOKEN='.length)
			)
			: null;

		if (!csrfToken) {
			status.textContent = 'CSRFトークンを取得できませんでした';
			return;
		}

		formData.append('_csrf', csrfToken);

		status.textContent = 'アップロード中...';

		fetch('/article/images/upload', {
			method: 'POST',
			body: formData
		})
			.then(res => res.json())
			.then(data => {

				const successCount = data.successCount ?? 0;
				const totalCount = data.totalCount ?? 0;
				const failureCount = totalCount - successCount;

				if (successCount > 0) {

					status.textContent = failureCount === 0
						? `${successCount}枚の画像をアップロードしました`
						: `${successCount}枚成功、${failureCount}枚失敗しました`;

					imageState.folderName = folderName || 'misc';
					imageState.page = 0;
					loadImageFolders();
					loadImageList();

				} else {

					status.textContent =
						data.results?.map(result =>
							`${result.fileName}: ${result.message}`
						).join(' / ')
						|| 'アップロードに失敗しました';
				}

				if (successCount > 0) {
					fileInput.value = '';
				}
			})
			.catch(err => {

				console.error(err);

				status.textContent =
					'アップロードに失敗しました';
			});
	}
);
