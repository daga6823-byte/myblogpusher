/**
 * template_facade.js
 *
 * テンプレート編集機能のエントリーポイント（ファサード）。
 *
 * 各機能の実装と呼び出し経路：
 *
 * ・template_state.js
 *   編集画面の状態管理
 *
 * ・template_api.js
 *   テンプレート操作APIとの通信
 *
 * ・template_grid_facade.js
 *   グリッド機能の窓口
 *   ├ template/grid/template_grid_events.js
 *   │  初期化とイベント登録
 *   │  └ template/grid/template_grid_row_column.js
 *   │     行・列の追加と削除
 *   ├ template/grid/template_grid_cell.js
 *   │  空セル要素の生成
 *   ├ template/grid/template_grid_restore.js
 *   │  グリッド復元
 *   │  ├ template/grid/template_grid_cell.js
 *   │  │  空セル要素の生成
 *   │  ├ template/grid/template_grid_cell_render.js
 *   │  │  DB登録済みセルの描画
 *   │  └ template/grid/template_grid_resize_handles.js
 *   │     サイズ変更ハンドル生成
 *   └ template/grid/template_grid_resize_handles.js
 *      サイズ変更ハンドル位置の更新
 *
 * ・template_save.js
 *   テンプレート保存
 *
 * ・template_cell_facade.js
 *   セル機能の窓口
 *
 * ・template_image.js
 *   画像機能
 *
 * ・image_facade.js
 *   画像操作の窓口
 *
 * このファイルを読み込むだけで、
 * テンプレート編集機能一式が有効になる。
 */

import "../template/template_state.js";
import "../template/template_api.js";
import "./template_grid_facade.js";
import "../template/template_save.js";
import "./template_cell_facade.js";
import "../template/template_image.js";
import "./image_facade.js";