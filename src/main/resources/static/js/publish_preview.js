/**
 * publish.preview.js
 * 英単語辞典への登録とスラッグの再生成を担当するJavaScript
 *
 * 形態素解析結果の単語を英語辞書へ登録し、
 * 登録成功後に辞書情報を使用して記事タイトルのスラッグを再生成する。
 *
 * 辞書登録とスラッグ再生成はPOST通信で行う。
 * 再生成したスラッグは画面上の入力欄と投稿フォームのhidden項目へ反映する。
 *
 * 投稿前確認画面の再読み込みやGETによる再取得は行わず、
 * 現在の画面を維持する。
 */

/**
 * CSRFトークンをCookieから取得する。
 *
 * XSRF-TOKEN Cookieの値を取得し、URLデコードして返す。
 * Cookieが存在しない場合はnullを返す。
 */
function getCsrfToken() {
	const cookie = document.cookie
		.split('; ')
		.find(row => row.startsWith('XSRF-TOKEN='));

	return cookie
		? decodeURIComponent(cookie.substring('XSRF-TOKEN='.length))
		: null;
}

function registerWord(btn) {
	const form = btn.closest('.dictionary-register-form');

	if (!form) {
		alert('辞書登録フォームを取得できません。');
		return;
	}

	// 表示中の変換結果をフォームに反映する
	syncEnglish(btn);

	const formData = new URLSearchParams(new FormData(form));

	fetch(form.action, {
		method: 'POST',
		headers: {
			'Content-Type': 'application/x-www-form-urlencoded',
			'X-Requested-With': 'XMLHttpRequest',
			'X-CSRF-TOKEN': getCsrfToken()
		},
		body: formData,
	})
		.then(response => {
			if (!response.ok) {
				throw new Error('辞書登録に失敗しました。');
			}

			// 登録した辞書を使ってスラッグを再生成する
			const workId = document.querySelector(
				'input[name="workId"]'
			).value;
			const title = document.querySelector(
				'input[name="title"]'
			).value;

			const params = new URLSearchParams({
				workId: workId,
				title: title
			});

			return fetch('/publish/generate-slug', {
				method: 'POST',
				headers: {
					'Content-Type': 'application/x-www-form-urlencoded',
					'X-CSRF-TOKEN': getCsrfToken()
				},
				body: params
			});
		})
		.then(response => {
			if (!response.ok) {
				throw new Error('スラッグの再生成に失敗しました。');
			}
			return response.text().then(text => {
				try {
					return JSON.parse(text);
				} catch (error) {
					console.error('スラッグ再生成APIのレスポンス:', text);
					throw new Error('スラッグ再生成APIからJSON以外の応答が返されました。');
				}
			});
		})
		.then(data => {
			document.getElementById('slugInput').value = data.slug;
			document.getElementById('slugHidden').value = data.slug;

			// 登録済みの単語を変換候補一覧から削除する
			const row = btn.closest('tr');
			if (row) {
				row.remove();
			}

			alert('辞書を登録しました。');
		})
}

/**
 * 投稿送信前処理
 *
 * ・投稿確認ダイアログを表示する
 * ・画面で編集したslugをhidden項目へ反映する
 * ・二重送信防止のため投稿ボタンを無効化する
 */
function publishSubmit() {

	if (!confirm("この記事を投稿しますか？")) {
		return false;
	}

	const form = document.getElementById("publishForm");

	if (!form) {
		alert('投稿フォームを取得できません。');
		return false;
	}

	const workIdInput = form.querySelector('input[name="workId"]');
	const slugInput = document.getElementById('slugInput');
	const slugHidden = document.getElementById('slugHidden');

	if (!workIdInput || !workIdInput.value || !slugInput || !slugHidden) {
		alert('記事情報を取得できません。');
		return false;
	}

	const slug = slugInput.value.trim();

	if (!slug) {
		alert('スラッグを入力してください。');
		return false;
	}

	// 確認画面で編集したslugを投稿リクエストへ反映する
	slugHidden.value = slug;

	const button = document.getElementById("publishButton");

	if (button) {
		button.disabled = true;
		button.textContent = "投稿中...";
	}

	// 元のタブで投稿リクエストを送信する
	form.target = "_self";

	form.submit();

	return false;
}


/**
 * 辞書登録用hidden値同期
 *
 * 表示用の英語変換結果(input)を、
 * 辞書登録フォーム送信用hiddenへ反映する。
 */
function syncEnglish(btn) {
	const row = btn.closest('tr');
	const convertedInput = row.querySelector('input[id^="converted_"]');

	row.querySelector('input[name="english"]').value = convertedInput.value;
}

/**
 * サムネイル選択モーダルを開く
 *
 * 既存の画像一覧をサムネイル選択用として使用する。
 */
const thumbnailSelectButton =
	document.getElementById('thumbnailSelectButton');

if (thumbnailSelectButton) {

	thumbnailSelectButton.addEventListener(
		'click',
		async function() {

			const { imageState } =
				await import('/js/image/image_state.js');

			const {
				loadImageFolders,
				loadImageCategories
			} = await import('/js/image/image_folders.js');

			const { loadImageList } =
				await import('/js/image/image_gallery.js');

			imageState.thumbnailMode = true;
			imageState.insertPosition = null;
			imageState.folderName = null;
			imageState.searchKeyword = '';
			imageState.sortType = 'dateDesc';
			imageState.page = 0;

			const searchInput =
				document.getElementById('imageSearchInput');

			if (searchInput) {
				searchInput.value = '';
			}

			const sortSelect =
				document.getElementById('imageSortSelect');

			if (sortSelect) {
				sortSelect.value = 'dateDesc';
			}

			loadImageFolders();
			loadImageCategories();
			loadImageList();

			document.getElementById('imageModal').style.display =
				'block';
		});
}

/**
 * 編集画面へ戻る前に、確認画面で変更したslugを保存する
 */
const publishBackButton =
	document.getElementById('publishBackButton');

if (publishBackButton) {
	publishBackButton.addEventListener('click', async function() {
		const workIdInput =
			document.querySelector(
				'#publishForm input[name="workId"]'
			);
		const slugInput = document.getElementById('slugInput');

		if (!workIdInput || !workIdInput.value || !slugInput) {
			alert('記事情報を取得できません。');
			return;
		}

		try {
			const response = await fetch('/publish/preview/slug', {
				method: 'POST',
				headers: {
					'Content-Type':
						'application/x-www-form-urlencoded',
					'X-CSRF-TOKEN': getCsrfToken()
				},
				body: new URLSearchParams({
					workId: workIdInput.value,
					slug: slugInput.value
				})
			});

			if (!response.ok) {
				throw new Error('スラッグ保存に失敗しました。');
			}

			location.href = '/article/edit?workId='
				+ encodeURIComponent(workIdInput.value);
		} catch (error) {
			console.error(error);
			alert('スラッグを保存できませんでした。');
		}
	});
}

/**
 * 投稿前確認画面の行またぎ結合セルの位置とサイズを設定する。
 *
 * ブラウザで計算された実際の列幅・行高・トラック間隔を使用する。
 */
function restorePublishMergedCells() {

	document.querySelectorAll('.mbp-template').forEach(grid => {

		const rows = Array.from(
			grid.querySelectorAll(':scope > .mbp-template-row')
		);

		const mergedCells = grid.querySelectorAll(
			':scope > .mbp-template-merged-cell'
		);

		if (mergedCells.length === 0) {
			return;
		}

		const gridStyle = getComputedStyle(grid);

		const rowHeights = gridStyle.gridTemplateRows
			.split(/\s+/)
			.map(parseFloat);

		const rowGap = parseFloat(gridStyle.rowGap) || 0;

		const gridRect = grid.getBoundingClientRect();

		mergedCells.forEach(cell => {

			const rowNumber = Number(cell.dataset.rowNumber);
			const columnNumber = Number(cell.dataset.columnNumber);
			const rowSpan = Number(cell.dataset.rowSpan);
			const columnSpan = Number(cell.dataset.columnSpan);

			const rowIndex = rows.findIndex(row =>
				Number(row.dataset.rowNumber) === rowNumber
			);

			if (
				rowIndex < 0
				|| columnNumber < 1
				|| rowSpan < 1
				|| columnSpan < 1
			) {
				return;
			}

			const row = rows[rowIndex];
			const rowStyle = getComputedStyle(row);
			const rowRect = row.getBoundingClientRect();

			const columnWidths = rowStyle.gridTemplateColumns
				.split(/\s+/)
				.map(parseFloat);

			const columnGap = parseFloat(rowStyle.columnGap) || 0;

			// 開始列より前の列幅と列間隔を合計する
			const left = columnWidths
				.slice(0, columnNumber - 1)
				.reduce((total, width) => total + width, 0)
				+ Math.max(0, columnNumber - 1) * columnGap;

			// 結合範囲の列幅と列間隔を合計する
			const width = columnWidths
				.slice(
					columnNumber - 1,
					columnNumber - 1 + columnSpan
				)
				.reduce((total, size) => total + size, 0)
				+ Math.max(0, columnSpan - 1) * columnGap;

			// 開始行より前の位置は実際の行位置から取得する
			const top = rowRect.top - gridRect.top;

			// 結合範囲の行高と行間隔を合計する
			const height = rowHeights
				.slice(rowIndex, rowIndex + rowSpan)
				.reduce((total, size) => total + size, 0)
				+ Math.max(0, rowSpan - 1) * rowGap;

			cell.style.left = `${rowRect.left - gridRect.left + left}px`;
			cell.style.top = `${top}px`;
			cell.style.width = `${width}px`;
			cell.style.height = `${height}px`;

		});

	});

}

/**
 * 投稿前確認画面のテンプレートを表示領域に合わせて縮小する。
 *
 * 元の列幅・行高・セル配置は変更せず、テンプレート全体を
 * zoomで縮小する。
 */
function fitPublishTemplate() {
	const preview = document.getElementById("articleContentPreview");
	const template = preview?.querySelector(".mbp-template");

	if (!preview || !template) return;

	template.style.zoom = "1";

	const availableWidth = preview.clientWidth;
	const templateWidth = template.getBoundingClientRect().width;

	if (availableWidth <= 0 || templateWidth <= 0) return;

	const scale = Math.min(1, availableWidth / templateWidth);
	template.style.zoom = String(scale);
}

document.addEventListener("DOMContentLoaded", () => {
	const preview = document.getElementById("articleContentPreview");
	if (!preview) return;

	const adjustTemplate = () => {
		restorePublishMergedCells();
		fitPublishTemplate();
	};

	adjustTemplate();

	preview.querySelectorAll("img").forEach(image => {
		if (!image.complete) {
			image.addEventListener("load", adjustTemplate, { once: true });
			image.addEventListener("error", adjustTemplate, { once: true });
		}
	});

	const resizeObserver = new ResizeObserver(adjustTemplate);
	resizeObserver.observe(preview);
});
