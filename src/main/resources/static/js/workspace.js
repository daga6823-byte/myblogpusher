// =====================================================
// workspace.js
//
// ワークスペース管理
// ・5秒後自動保存
// ・セッション維持(KeepAlive)
// =====================================================

// -----------------------------------------------------
// 自動保存タイマー
//
// 入力のたびにリセットされる
// -----------------------------------------------------
let workspaceTimer;
let workspaceSavePromise = Promise.resolve();

// -----------------------------------------------------
// ワークスペースをサーバへ保存する
//
// categorySelectから編集中のカテゴリーPathを取得して保存する。
// -----------------------------------------------------
function saveWorkspace() {

	const data = {
		title: document.getElementById('title').value,
		content: document.getElementById('content').value,
		hugoPath: document.getElementById('categorySelect').value || null
	};

	workspaceSavePromise = workspaceSavePromise
		.catch(() => { })
		.then(() => fetch('/article/workspace/save', {
			method: 'POST',
			headers: {
				'Content-Type': 'application/json'
			},
			body: JSON.stringify(data)
		}))
		.then(response => {
			if (!response.ok) {
				throw new Error(`ワークスペース保存失敗: ${response.status}`);
			}
		})
		.catch(err => {
			console.error(err);
			throw err;
		});

	return workspaceSavePromise;
}

// -----------------------------------------------------
// 自動保存予約
//
// 最後の入力から5秒経過したら保存する
// 入力が続く間はタイマーをリセットする
// -----------------------------------------------------
function scheduleWorkspaceSave() {

	clearTimeout(workspaceTimer);

	workspaceTimer = setTimeout(() => {

		saveWorkspace();

	}, 5000);
}

// -----------------------------------------------------
// タイトル・本文編集時に自動保存予約
// -----------------------------------------------------
['title', 'content'].forEach(id => {

	const el = document.getElementById(id);

	if (el) {

		el.addEventListener('input', scheduleWorkspaceSave);

	}

});

// -----------------------------------------------------
// セッション維持
//
// 編集中にセッション切れにならないよう
// 10分ごとにKeepAliveを送信する。
// セッション切れを検知したら送信を停止する。
// -----------------------------------------------------

const keepAliveTimer = setInterval(async () => {

	try {

		const csrfToken = document.cookie
			.split('; ')
			.find(row => row.startsWith('XSRF-TOKEN='))
			?.split('=')[1];

		const response = await fetch('/article/session/keepalive', {
			method: 'POST',
			headers: {
				'X-CSRF-TOKEN': decodeURIComponent(csrfToken || '')
			}
		});

		if (response.status === 401) {
			clearInterval(keepAliveTimer);
			console.info('セッションが切れたためKeepAliveを停止しました');
		}

	} catch (err) {

		console.error(err);

	}

}, 10 * 60 * 1000);

// -----------------------------------------------------
// 一時保存時の自動保存競合を防止
// -----------------------------------------------------
const saveButton =
	document.querySelector('button[formaction="/article/save"]');

if (saveButton) {

	saveButton.addEventListener('click', async function(event) {

		event.preventDefault();

		clearTimeout(workspaceTimer);

		saveButton.disabled = true;

		try {

			await workspaceSavePromise;

			saveButton.form.requestSubmit(saveButton);

		} catch (err) {

			console.error(err);

			alert('ワークスペースの保存に失敗しました');

		} finally {

			saveButton.disabled = false;

		}

	});

}

