# 【數據通】多維度數據分類與統計分析系統 (G9 期末作品)

在日常生活與專題報告中，整理大量結構化明細資料若僅依賴人工分類、加總與篩選，容易耗時費力且難以回溯。本系統以 **Java** 打造純文字終端機介面，整合五種經典資料結構，提供即時彙整統計、多維度篩選、雙向復原/重做與批次任務排程功能。

## 組員名單
* **組長**：黃建瑋
* **組員**：葉家佑、黎翔宇、魏崠洺、孫麗美

## 核心資料結構應用
| 資料結構 | 實作類別 | 系統功能對應 |
| :--- | :--- | :--- |
| **List** | `ArrayList` | 儲存原始匯入資料與當前篩選後的交易物件清單 |
| **Set** | `TreeSet` | 匯入時自動萃取並排序不重複的分類標籤 |
| **Map** | `HashMap` | 以分類名稱為 Key、統計物件為 Value，單次掃描計算筆數/總和/平均/佔比 |
| **Stack** | `ArrayDeque` | 雙向歷史堆疊，支援多層篩選復原 (`Undo`) 與重做 (`Redo`) |
| **Queue** | `ArrayDeque` | 先進先出 (`FIFO`) 批次分析任務排程器，可一鍵依序執行 |

## 專案結構
```text
G9_DataFlow_Project/
├── src/
│   └── DataFlowSystem.java    # 主程式原始碼 (含完整 Javadoc 與中文註解)
├── nbproject/                 # NetBeans 專案設定檔 (可直接 Open Project)
├── sample_data.csv            # 測試用範例 CSV 資料 (UTF-8)
├── .gitignore                 # Git 忽略規則
└── README.md                  # 專案說明文件
```

## 開啟與執行方式
### 方法一：使用 Apache NetBeans（推薦）
1. 下載或 `git clone` 本倉庫至本機。
2. 開啟 NetBeans，點選 **File → Open Project...**，選擇 `G9_DataFlow_Project` 資料夾。
3. 按下 **Run (F6)** 即可啟動終端機介面。

### 方法二：使用 VS Code / 終端機指令
確保已安裝 JDK 17 以上版本，於專案根目錄執行：
```bash
javac -encoding UTF-8 src/DataFlowSystem.java
java -cp src DataFlowSystem
```

## 快速操作導覽
1. 啟動後輸入 `1`，直接按 `Enter` 載入內建 12 筆範例，或輸入 `sample_data.csv` 讀取外部檔案。
2. 輸入 `2` 查看 **Map 分類統計彙整報表與長條圖**（支援切換排序模式）。
3. 輸入 `3` 執行 **多維度篩選**（類別／金額區間／關鍵字），再用 `4` (Undo) 與 `5` (Redo) 體驗堆疊回溯。
4. 輸入 `6` 將多個指令排入 **Queue 佇列**，再輸入 `7` 一鍵批次執行。
5. 輸入 `9` 將目前統計結果匯出成 Excel 可直接開啟不亂碼的 CSV 報表。
