/**
 * image_folders.js
 *
 * 画像モーダルのフォルダ階層表示と作成を担当する。
 */

import { imageState } from './image_state.js';

let folderPaths = [];
let folderLoadPromise = null;

// 記事カテゴリーに対応する既定フォルダを取得する。
export function loadDefaultFolderName() {
	const categorySelect =
		document.getElementById('categorySelect');

	if (!categorySelect || !categorySelect.value) {
		return;
	}

	fetch('/article/images/default-folder?categoryId='
		+ encodeURIComponent(categorySelect.value))
		.then(response => {
			if (!response.ok) {
				throw new Error('既定フォルダを取得できませんでした。');
			}

			return response.json();
		})
		.then(data => {
			const folderPathInput =
				document.getElementById('imageFolderPathInput');

			if (folderPathInput && data.folderName) {
				folderPathInput.value = data.folderName;
			}
		})
		.catch(error => {
			console.error(
				'画像デフォルトフォルダの取得に失敗しました',
				error);
		});
}

// 既存呼び出しとの互換性を保ち、階層フォルダ一覧を読み込む。
export function loadImageCategories() {
	return loadImageFolders();
}

// フォルダパス一覧を取得して階層表示を更新する。
export function loadImageFolders() {
	const breadcrumb =
		document.getElementById('imageFolderBreadcrumb');
	const children =
		document.getElementById('imageFolderChildren');

	if (!breadcrumb || !children) {
		return Promise.resolve();
	}

	if (folderLoadPromise) {
		return folderLoadPromise;
	}

	folderLoadPromise = fetch('/image/folders')
		.then(response => {
			if (!response.ok) {
				throw new Error('フォルダ一覧を取得できませんでした。');
			}

			return response.json();
		})
		.then(folders => {
			if (!Array.isArray(folders)
				|| folders.some(folder => typeof folder !== 'string')) {
				throw new Error('フォルダ一覧の形式が不正です。');
			}

			folderPaths = [...new Set(folders)]
				.sort((a, b) => a.localeCompare(b, 'ja'));

			renderFolderBrowser(breadcrumb, children);
		})
		.catch(error => {
			console.error('フォルダ一覧の取得に失敗しました', error);
			breadcrumb.replaceChildren();
			children.textContent =
				'フォルダ一覧を読み込めませんでした。';
		})
		.finally(() => {
			folderLoadPromise = null;
		});

	return folderLoadPromise;
}

function renderFolderBrowser(breadcrumb, children) {
	const currentPath = imageState.folderName || '';

	breadcrumb.replaceChildren();

	const breadcrumbItems = [{ name: 'すべて', path: '' }];
	let path = '';

	for (const segment of currentPath.split('/').filter(Boolean)) {
		path = path ? `${path}/${segment}` : segment;
		breadcrumbItems.push({ name: segment, path });
	}

	breadcrumbItems.forEach((item, index) => {
		const button = document.createElement('button');
		button.type = 'button';
		button.dataset.folderPath = item.path;
		button.textContent = item.name;

		if (index === breadcrumbItems.length - 1) {
			button.setAttribute('aria-current', 'location');
		}

		breadcrumb.appendChild(button);

		if (index < breadcrumbItems.length - 1) {
			breadcrumb.appendChild(
				document.createTextNode(' / ')
			);
		}
	});

	children.replaceChildren();

	const prefix = currentPath ? `${currentPath}/` : '';
	const childNames = new Set();

	for (const folderPath of folderPaths) {
		if (folderPath === currentPath
			|| !folderPath.startsWith(prefix)) {
			continue;
		}

		const remainingPath = folderPath.substring(prefix.length);
		const childName = remainingPath.split('/')[0];

		if (childName) {
			childNames.add(childName);
		}
	}

	const sortedChildNames = [...childNames]
		.sort((a, b) => a.localeCompare(b, 'ja'));

	if (sortedChildNames.length === 0) {
		children.textContent = '子フォルダはありません。';
		return;
	}

	for (const childName of sortedChildNames) {
		const button = document.createElement('button');
		button.type = 'button';
		button.dataset.folderPath = prefix + childName;
		button.textContent = childName;
		children.appendChild(button);
	}
}

function getCsrfToken() {
	const cookie = document.cookie
		.split(';')
		.map(value => value.trim())
		.find(value => value.startsWith('XSRF-TOKEN='));

	return cookie
		? decodeURIComponent(cookie.substring('XSRF-TOKEN='.length))
		: null;
}

const createFolderButton =
	document.getElementById('createImageFolderButton');

if (createFolderButton) {
	createFolderButton.addEventListener('click', async () => {
		const input =
			document.getElementById('newImageFolderPath');
		const status =
			document.getElementById('folderCreateStatus');
		const folderPath = input?.value.trim();

		if (!folderPath) {
			if (status) {
				status.textContent = 'フォルダパスを入力してください。';
			}
			return;
		}

		const csrfToken = getCsrfToken();

		if (!csrfToken) {
			if (status) {
				status.textContent =
					'CSRFトークンを取得できませんでした。';
			}
			return;
		}

		createFolderButton.disabled = true;

		try {
			const response = await fetch('/image/folder/create', {
				method: 'POST',
				headers: {
					'Content-Type':
						'application/x-www-form-urlencoded',
					'X-CSRF-TOKEN': csrfToken
				},
				body: new URLSearchParams({ folderPath })
			});

			const result = await response.json();

			if (!response.ok || result.result !== 'ok') {
				throw new Error(
					result.message || 'フォルダを作成できませんでした。'
				);
			}

			input.value = '';

			imageState.folderName = folderPath;
			imageState.page = 0;

			const uploadFolderInput =
				document.getElementById('imageFolderPathInput');

			if (uploadFolderInput instanceof HTMLInputElement) {
				uploadFolderInput.value = folderPath;
			}

			input.value = '';

			if (status) {
				status.textContent = 'フォルダを作成しました。';
			}

			await loadImageFolders();
		} catch (error) {
			console.error(error);

			if (status) {
				status.textContent = error instanceof Error
					? error.message
					: 'フォルダを作成できませんでした。';
			}
		} finally {
			createFolderButton.disabled = false;
		}
	});
}