/**
 * template_state.js
 *
 * テンプレート編集機能の共有状態を管理する。
 */
export const templateState = {

    grid: null,

    rowCount: 1,

    columnCount: 1,

    // 行ごとの列数を管理する。
    columnCountsByRow: {},

    selectedCell: null,

    selectedCells: []

};