
/**
 * template_grid_resize.js
 *
 * ハンドルのドラッグによる行高・列幅の変更操作を担当する。
 *
 * ドラッグ中は画面上のサイズだけを更新し、ドラッグ終了時にDBへ保存する。
 * 保存に失敗した場合やドラッグがキャンセルされた場合は、開始時のサイズへ戻す。
 * DBへの保存は template_grid_resize_save.js が担当する。
 */
import { templateState } from "../template_state.js";
import { getGridTrackSizes } from "./template_grid_tracks.js";
import { saveGridTrackSizes } from "./template_grid_resize_save.js";

/**
 * サイズ変更を開始する。
 *
 * 列幅変更は対象行のグリッドを操作する。
 * 行高変更は親グリッドを操作する。
 *
 * 内部境界は隣接2トラックを調整し、
 * 外周は対象トラックだけを調整する。
 */
export function startGridResize(event, onSizeChanged) {
	event.preventDefault();
	event.stopPropagation();

	const handle = event.currentTarget;
	const type = handle.dataset.resizeType;
	const index = Number(handle.dataset.resizeIndex);
	const edge = handle.dataset.resizeEdge || null;

	const rowNumber = type === "column"
		? Number(handle.dataset.rowNumber)
		: null;

	const grid = templateState.grid;

	if (!grid) {
		return;
	}

	// 列幅変更の場合は対象行のグリッドを取得する。
	const targetGrid = type === "column"
		? grid.querySelector(
			`.template-grid-row[data-row-number="${rowNumber}"]`
		)
		: grid;

	if (!targetGrid) {
		return;
	}

	const originalGridWidth = targetGrid.style.width;
	const originalGridHeight = targetGrid.style.height;

	const sizes = type === "column"
		? getGridTrackSizes(rowNumber)
		: getGridTrackSizes();

	const originalSizes = type === "column"
		? [...sizes.columns]
		: [...sizes.rows];

	const isOuter = edge !== null;

	if (
		!Number.isInteger(index)
		|| index < 0
		|| index >= originalSizes.length
	) {
		return;
	}

	if (isOuter && originalSizes.length < 2) {
		return;
	}

	if (!isOuter && index >= originalSizes.length - 1) {
		return;
	}

	if (
		isOuter
		&& (
			(edge === "start" && index !== 0)
			|| (edge === "end" && index !== originalSizes.length - 1)
		)
	) {
		return;
	}

	const originalFirstSize = originalSizes[index];

	const originalSecondSize = isOuter
		? null
		: originalSizes[index + 1];

	const totalSize = isOuter
		? null
		: originalFirstSize + originalSecondSize;

	if (
		!isOuter
		&& (!Number.isFinite(totalSize) || totalSize <= 0)
	) {
		alert("隣接する行の合計高さが0のため、リサイズできません。");
		return;
	}

	const startPosition = type === "column"
		? event.clientX
		: event.clientY;

	const pointerId = event.pointerId;

	handle.setPointerCapture(pointerId);

	let newFirstSize = originalFirstSize;
	let newSecondSize = originalSecondSize;
	let newOuterSize = originalFirstSize;

	/**
	 * ドラッグ位置からサイズを計算する。
	 */
	const calculateSizes = currentPosition => {
		const difference = currentPosition - startPosition;

		if (isOuter) {
			const direction = edge === "start" ? -1 : 1;

			newOuterSize = Math.max(
				20,
				originalFirstSize + difference * direction
			);

			return;
		}

		const minimumSize = Math.min(20, totalSize / 2);

		newFirstSize = Math.max(
			minimumSize,
			Math.min(
				totalSize - minimumSize,
				originalFirstSize + difference
			)
		);

		newSecondSize = totalSize - newFirstSize;
	};

	/**
	 * 現在のサイズを対象グリッドに反映する。
	 */
	const applySizes = () => {
		const definitions = originalSizes.map(
			(size, trackIndex) => {
				if (isOuter) {
					return trackIndex === index
						? `${newOuterSize}px`
						: `${size}px`;
				}

				if (trackIndex === index) {
					return `${newFirstSize}px`;
				}

				if (trackIndex === index + 1) {
					return `${newSecondSize}px`;
				}

				return `${size}px`;
			}
		);

		if (type === "column") {
			targetGrid.style.gridTemplateColumns =
				definitions.join(" ");
		} else {
			targetGrid.style.gridTemplateRows =
				definitions.join(" ");
		}

		if (isOuter) {
			const computedStyle = getComputedStyle(targetGrid);

			const totalTrackSize = originalSizes.reduce(
				(total, size, trackIndex) => {
					return total + (
						trackIndex === index
							? newOuterSize
							: size
					);
				},
				0
			);

			if (type === "column") {
				const extraWidth =
					(parseFloat(computedStyle.paddingLeft) || 0)
					+ (parseFloat(computedStyle.paddingRight) || 0)
					+ (parseFloat(computedStyle.borderLeftWidth) || 0)
					+ (parseFloat(computedStyle.borderRightWidth) || 0);

				targetGrid.style.width =
					`${totalTrackSize + extraWidth}px`;
			} else {
				const extraHeight =
					(parseFloat(computedStyle.paddingTop) || 0)
					+ (parseFloat(computedStyle.paddingBottom) || 0)
					+ (parseFloat(computedStyle.borderTopWidth) || 0)
					+ (parseFloat(computedStyle.borderBottomWidth) || 0);

				targetGrid.style.height =
					`${totalTrackSize + extraHeight}px`;
			}
		}

		onSizeChanged();
	};

	/**
	 * ドラッグ開始時のサイズに戻す。
	 */
	const restoreOriginalSize = () => {
		const definitions = originalSizes.map(
			size => `${size}px`
		);

		if (type === "column") {
			targetGrid.style.gridTemplateColumns =
				definitions.join(" ");
			targetGrid.style.width = originalGridWidth;
		} else {
			targetGrid.style.gridTemplateRows =
				definitions.join(" ");
			targetGrid.style.height = originalGridHeight;
		}

		onSizeChanged();
	};

	const removePointerEvents = () => {
		handle.removeEventListener("pointermove", onPointerMove);
		handle.removeEventListener("pointerup", onPointerUp);
		handle.removeEventListener("pointercancel", onPointerCancel);
	};

	const onPointerMove = moveEvent => {
		if (moveEvent.pointerId !== pointerId) {
			return;
		}

		const currentPosition = type === "column"
			? moveEvent.clientX
			: moveEvent.clientY;

		calculateSizes(currentPosition);
		applySizes();
	};

	const onPointerUp = async upEvent => {
		if (upEvent.pointerId !== pointerId) {
			return;
		}

		removePointerEvents();

		const currentPosition = type === "column"
			? upEvent.clientX
			: upEvent.clientY;

		calculateSizes(currentPosition);
		applySizes();

		try {
			if (isOuter) {
				const saveIndex = edge === "start"
					? 0
					: originalSizes.length - 2;

				const firstSize = edge === "start"
					? newOuterSize
					: originalSizes[saveIndex];

				const secondSize = edge === "start"
					? originalSizes[1]
					: newOuterSize;

				await saveGridTrackSizes(
					type,
					saveIndex,
					firstSize / 5,
					secondSize / 5,
					rowNumber
				);
			} else {
				await saveGridTrackSizes(
					type,
					index,
					newFirstSize / 5,
					newSecondSize / 5,
					rowNumber
				);
			}
		} catch (error) {
			restoreOriginalSize();
			alert(error.message);
		}
	};

	const onPointerCancel = cancelEvent => {
		if (cancelEvent.pointerId !== pointerId) {
			return;
		}

		removePointerEvents();
		restoreOriginalSize();
	};

	handle.addEventListener("pointermove", onPointerMove);
	handle.addEventListener("pointerup", onPointerUp);
	handle.addEventListener("pointercancel", onPointerCancel);
}
