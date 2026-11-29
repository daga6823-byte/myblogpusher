/**
 * template_grid_tracks.js
 *
 * グリッドの行高・列幅の取得を担当する。
 *
 * 行高は親グリッドから取得し、
 * 列幅は指定された行の行グリッドから取得する。
 */
import { templateState } from "../template_state.js";

/**
 * グリッドのトラックサイズを取得する。
 *
 * @param {number|null} rowNumber 列幅を取得する対象行番号
 * @returns {Object} 行高・列幅・余白情報
 */
export function getGridTrackSizes(rowNumber = null) {

	const grid = templateState.grid;

	if (!grid) {

		throw new Error("グリッドが見つかりません。");

	}

	const parseTrackSizes = value => {

		const tracks = value.trim().split(/\s+/);

		return tracks.map(track => {

			if (!/^-?(?:\d+\.?\d*|\.\d+)px$/.test(track)) {

				throw new Error(
					`グリッドのトラックサイズが不正です: ${track}`
				);

			}

			return parseFloat(track);

		});

	};

	// 行高は親グリッドから取得する。
	const gridStyle = getComputedStyle(grid);

	const rows = parseTrackSizes(gridStyle.gridTemplateRows);

	if (rows.length !== templateState.rowCount) {

		throw new Error(
			"グリッドの行サイズを正しく取得できません。"
		);

	}

	let columns = [];

	let columnGap = 0;

	// 列幅は指定された行のグリッドから取得する。
	if (rowNumber !== null) {

		const rowGrid = grid.querySelector(
			`.template-grid-row[data-row-number="${Number(rowNumber)}"]`
		);

		if (!rowGrid) {

			throw new Error("列幅の取得対象行が見つかりません。");

		}

		const rowStyle = getComputedStyle(rowGrid);

		columns = parseTrackSizes(rowStyle.gridTemplateColumns);

		const expectedCount =
			templateState.columnCountsByRow?.[Number(rowNumber)];

		if (
			expectedCount === undefined
			|| columns.length !== expectedCount
		) {

			throw new Error(
				"グリッドの列サイズを正しく取得できません。"
			);

		}

		columnGap = parseFloat(rowStyle.columnGap) || 0;

	}

	return {

		columns,

		rows,

		columnGap,

		rowGap: parseFloat(gridStyle.rowGap) || 0,

		paddingLeft: parseFloat(gridStyle.paddingLeft) || 0,

		paddingTop: parseFloat(gridStyle.paddingTop) || 0

	};

}