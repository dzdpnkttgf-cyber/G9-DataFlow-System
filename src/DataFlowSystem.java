import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Scanner;
import java.util.Set;
import java.util.TreeSet;

/**
 * 【數據通】多維度數據分類與統計分析系統 (G9 期末作品整合版)
 *
 * <p>組員名單：
 * <ul>
 *   <li>組長：黃建瑋</li>
 *   <li>組員：葉家佑、黎翔宇、魏崠洺、孫麗美</li>
 * </ul>
 *
 * <p>本系統整合五種核心資料結構以解決人工整理大量結構化明細資料的痛點：
 * <ul>
 *   <li><b>List (ArrayList)</b>：依序儲存原始與當前篩選後的每一筆交易物件。</li>
 *   <li><b>Set (TreeSet)</b>：自動過濾重複的分類名稱，並依字典序維護類別標籤清單。</li>
 *   <li><b>Map (HashMap)</b>：以分類名稱為 Key、統計物件為 Value，單次掃描完成聚合分析。</li>
 *   <li><b>Stack (ArrayDeque)</b>：實作雙向歷史堆疊，支援多層篩選復原 (Undo) 與重做 (Redo)。</li>
 *   <li><b>Queue (ArrayDeque)</b>：實作先進先出 (FIFO) 批次分析任務排程器，可一鍵依序執行。</li>
 * </ul>
 *
 * @author G9 專題小組
 * @version 2.0 (整合強化版)
 */
public class DataFlowSystem {

    /**
     * 單筆交易／數據紀錄物件。
     * 使用 {@link BigDecimal} 儲存金額，避免浮點數 (double) 在加總與計算佔比時產生精度誤差。
     */
    static class Record {
        private final String id;
        private final String category;
        private final String itemName;
        private final BigDecimal amount;

        public Record(String id, String category, String itemName, BigDecimal amount) {
            this.id = id;
            this.category = category;
            this.itemName = itemName;
            this.amount = amount;
        }

        public String getId() { return id; }
        public String getCategory() { return category; }
        public String getItemName() { return itemName; }
        public BigDecimal getAmount() { return amount; }
    }

    /**
     * 分類統計彙整物件 (作為 Map 的 Value)。
     * 記錄單一類別的資料筆數與總金額，並提供平均金額計算方法。
     */
    static class CategoryStats {
        int count = 0;
        BigDecimal totalAmount = BigDecimal.ZERO;

        /** 新增一筆資料至該類別統計中 */
        void add(BigDecimal amount) {
            this.count++;
            this.totalAmount = this.totalAmount.add(amount);
        }

        /** 計算該類別平均金額，四捨五入至小數點後兩位 */
        BigDecimal getAverage() {
            if (count == 0) {
                return BigDecimal.ZERO;
            }
            return totalAmount.divide(BigDecimal.valueOf(count), 2, RoundingMode.HALF_UP);
        }
    }

    /**
     * 批次分析任務物件 (作為 Queue 的元素)。
     * 支援四種可排程指令：顯示報表、依類別篩選、依最低金額篩選、匯出 CSV 報表。
     */
    static class BatchTask {
        enum Type {
            SHOW_REPORT,
            FILTER_CATEGORY,
            FILTER_MIN_AMOUNT,
            EXPORT_CSV
        }

        final Type type;
        final String param;

        BatchTask(Type type, String param) {
            this.type = type;
            this.param = param;
        }

        @Override
        public String toString() {
            return switch (type) {
                case SHOW_REPORT -> "顯示全部分類統計報表 (含長條圖)";
                case FILTER_CATEGORY -> "依類別篩選 [" + param + "]";
                case FILTER_MIN_AMOUNT -> "依最低金額篩選 [>= " + param + "]";
                case EXPORT_CSV -> "匯出目前統計報表至 [" + param + "]";
            };
        }
    }

    // ==================== 五大核心資料結構 ====================
    /** List：原始匯入之完整資料區（永不覆蓋，供追蹤總筆數與參考） */
    private final List<Record> rawDataList = new ArrayList<>();

    /** List：當前分析／篩選中的資料集 */
    private List<Record> currentDataList = new ArrayList<>();

    /** Set：不重複分類標籤集合，使用 TreeSet 自動排序 */
    private final Set<String> categorySet = new TreeSet<>();

    /** Stack：多層篩選復原堆疊 (Undo)，使用官方推薦的 ArrayDeque 實作 Stack 語意 */
    private final Deque<List<Record>> undoStack = new ArrayDeque<>();

    /** Stack：多層篩選重做堆疊 (Redo)，在執行 Undo 後可隨時前進還原 */
    private final Deque<List<Record>> redoStack = new ArrayDeque<>();

    /** Queue：批次分析任務排程佇列 (FIFO)，使用 ArrayDeque 實作 Queue 語意 */
    private final Queue<BatchTask> taskQueue = new ArrayDeque<>();

    // ==================== 系統控制變數 ====================
    private final Scanner scanner = new Scanner(System.in, StandardCharsets.UTF_8);
    private String sortMode = "TOTAL_DESC"; // 報表預設排序：總金額由高至低

    public static void main(String[] args) {
        new DataFlowSystem().run();
    }

    /**
     * 主程式迴圈：持續顯示終端機選單與接收使用者操作指令。
     */
    public void run() {
        while (true) {
            printHeaderAndMenu();
            System.out.print("請輸入操作選項 > ");
            String choice = scanner.nextLine().trim();

            switch (choice) {
                case "1" -> { handleImportMenu(); pause(); }
                case "2" -> { displaySummaryReport(); pause(); }
                case "3" -> { handleFilterMenu(); pause(); }
                case "4" -> { handleUndoFilter(); pause(); }
                case "5" -> { handleRedoFilter(); pause(); }
                case "6" -> { handleAddBatchTask(); pause(); }
                case "7" -> { handleExecuteBatchTasks(); pause(); }
                case "8" -> { displayDetailRecords(); pause(); }
                case "9" -> { handleExportReportPrompt(); pause(); }
                case "0" -> {
                    System.out.println("\n感謝使用【數據通】多維度數據分類與統計分析系統，程式已安全結束。");
                    return;
                }
                default -> {
                    System.out.println("[提示] 無效的選項，請輸入 0 ~ 9 之間的數字。");
                    pause();
                }
            }
        }
    }

    /**
     * 印出系統標頭、即時資料結構狀態列與主功能選單。
     */
    private void printHeaderAndMenu() {
        int stackDepth = undoStack.size() + 1;
        System.out.println("\n========================================================================");
        System.out.println("【數據通】多維度數據分類與統計分析系統 (G9 期末作品整合版)");
        System.out.println("========================================================================");
        System.out.printf("[系統狀態] 原始(List): %d 筆 | 當前: %d 筆 | 類別數(Set): %d 類 | 篩選層級(Stack): %d 層 (Redo:%d)%n",
                rawDataList.size(), currentDataList.size(), categorySet.size(), stackDepth, redoStack.size());
        System.out.printf("[任務佇列] 待執行批次任務(Queue): %d 項 | 報表排序: %s%n",
                taskQueue.size(), getSortModeLabel());
        System.out.println("------------------------------------------------------------------------");
        System.out.println("【功能選單】");
        System.out.println("  1. 匯入 CSV / 文字數據檔 (或載入內建範例資料)");
        System.out.println("  2. 顯示全部分類統計報表 + 視覺化長條圖 (Map 聚合分析)");
        System.out.println("  3. 多維度條件篩選 (類別 / 金額區間 / 關鍵字 → 推入 Stack)");
        System.out.println("  4. 返回上一步篩選結果 (Stack Undo)");
        System.out.println("  5. 重做下一步篩選結果 (Stack Redo)");
        System.out.println("  6. 新增批次分析指令至佇列 (Queue 排程)");
        System.out.println("  7. 執行所有批次分析任務 (Queue FIFO)");
        System.out.println("  8. 檢視當前資料明細清單");
        System.out.println("  9. 匯出目前分類統計報表 (UTF-8 CSV)");
        System.out.println("  0. 離開系統");
        System.out.println("------------------------------------------------------------------------");
    }

    private String getSortModeLabel() {
        return switch (sortMode) {
            case "COUNT_DESC" -> "筆數由多到少";
            case "AVG_DESC" -> "平均金額由高到低";
            default -> "總金額由高到低";
        };
    }

    // ==================== 1. 資料匯入模組 ====================
    private void handleImportMenu() {
        System.out.print("請輸入 CSV 檔案路徑 (例如 sample_data.csv，直接按 Enter 載入內建 12 筆範例): ");
        String path = scanner.nextLine().trim();

        if (path.isEmpty()) {
            loadSampleData();
            System.out.println("[成功] 已載入內建範例資料，共 " + rawDataList.size() + " 筆。");
        } else {
            importFromCsv(path);
        }
    }

    /** 載入內建示範資料，方便初次體驗與課堂 Demo */
    private void loadSampleData() {
        resetAllData();
        List<Record> samples = List.of(
                new Record("T001", "餐飲美食", "早餐蛋餅豆漿", new BigDecimal("85")),
                new Record("T002", "交通通勤", "捷運月票儲值", new BigDecimal("1200")),
                new Record("T003", "餐飲美食", "商業午餐便當", new BigDecimal("150")),
                new Record("T004", "書籍文具", "Java 資料結構教科書", new BigDecimal("680")),
                new Record("T005", "生活日用", "洗衣精與衛生紙", new BigDecimal("420")),
                new Record("T006", "娛樂消費", "電影票", new BigDecimal("320")),
                new Record("T007", "餐飲美食", "手搖飲料", new BigDecimal("65")),
                new Record("T008", "交通通勤", "公車單程票", new BigDecimal("15")),
                new Record("T009", "生活日用", "洗髮精", new BigDecimal("260")),
                new Record("T010", "娛樂消費", "音樂串流訂閱", new BigDecimal("149")),
                new Record("T011", "書籍文具", "活頁筆記本與原子筆", new BigDecimal("180")),
                new Record("T012", "餐飲美食", "晚餐火鍋聚餐", new BigDecimal("520"))
        );
        for (Record r : samples) {
            rawDataList.add(r);
            categorySet.add(r.getCategory());
        }
        currentDataList = new ArrayList<>(rawDataList);
    }

    /**
     * 從 CSV 檔案匯入資料。
     * 支援兩種欄位格式：
     * 1) 分類,項目名稱,金額
     * 2) 編號,分類,項目名稱,金額
     * 內建 UTF-8 BOM 移除與標題列/格式錯誤列自動略過機制。
     */
    private void importFromCsv(String filePath) {
        List<Record> loaded = new ArrayList<>();
        Set<String> newCategories = new TreeSet<>();
        int skipped = 0;

        try (BufferedReader br = new BufferedReader(
                new InputStreamReader(new FileInputStream(filePath), StandardCharsets.UTF_8))) {
            String line;
            int lineNo = 0;
            while ((line = br.readLine()) != null) {
                lineNo++;
                // 移除 Excel UTF-8 CSV 常見的 BOM 字元
                line = line.replace("\uFEFF", "").trim();
                if (line.isEmpty()) continue;

                String[] parts = line.split(",");
                try {
                    String id, category, item;
                    BigDecimal amount;
                    if (parts.length >= 4) {
                        id = parts[0].trim();
                        category = parts[1].trim();
                        item = parts[2].trim();
                        amount = new BigDecimal(parts[3].trim());
                    } else if (parts.length == 3) {
                        id = "R" + lineNo;
                        category = parts[0].trim();
                        item = parts[1].trim();
                        amount = new BigDecimal(parts[2].trim());
                    } else {
                        skipped++;
                        continue;
                    }

                    if (category.isEmpty() || amount.compareTo(BigDecimal.ZERO) < 0) {
                        skipped++;
                        continue;
                    }
                    loaded.add(new Record(id, category, item, amount));
                    newCategories.add(category);
                } catch (NumberFormatException e) {
                    // 標題列或金額格式錯誤的資料列自動略過
                    skipped++;
                }
            }

            if (loaded.isEmpty()) {
                System.out.println("[警告] 檔案中未讀取到任何有效資料，原有資料維持不變。");
                return;
            }

            resetAllData();
            rawDataList.addAll(loaded);
            categorySet.addAll(newCategories);
            currentDataList = new ArrayList<>(rawDataList);
            System.out.printf("[成功] 匯入 %d 筆資料，略過 %d 列無效或標題資料。%n", loaded.size(), skipped);

        } catch (IOException e) {
            System.out.println("[錯誤] 無法讀取檔案：" + e.getMessage());
        }
    }

    private void resetAllData() {
        rawDataList.clear();
        currentDataList.clear();
        categorySet.clear();
        undoStack.clear();
        redoStack.clear();
    }

    // ==================== 2. Map 統計彙整報表 ====================
    private Map<String, CategoryStats> computeCategoryStats(BigDecimal[] outGrandTotal) {
        Map<String, CategoryStats> statsMap = new HashMap<>();
        BigDecimal grandTotal = BigDecimal.ZERO;
        for (Record r : currentDataList) {
            statsMap.computeIfAbsent(r.getCategory(), k -> new CategoryStats()).add(r.getAmount());
            grandTotal = grandTotal.add(r.getAmount());
        }
        outGrandTotal[0] = grandTotal;
        return statsMap;
    }

    private void displaySummaryReport() {
        if (currentDataList.isEmpty()) {
            System.out.println("[提示] 目前沒有可供分析的資料，請先執行「1. 匯入資料」。");
            return;
        }

        System.out.print("選擇報表排序 (1:總金額高→低, 2:筆數多→少, 3:平均高→低, Enter維持目前): ");
        String s = scanner.nextLine().trim();
        if ("1".equals(s)) sortMode = "TOTAL_DESC";
        else if ("2".equals(s)) sortMode = "COUNT_DESC";
        else if ("3".equals(s)) sortMode = "AVG_DESC";

        BigDecimal[] grandHolder = new BigDecimal[1];
        Map<String, CategoryStats> statsMap = computeCategoryStats(grandHolder);
        BigDecimal grandTotal = grandHolder[0];

        List<Map.Entry<String, CategoryStats>> sortedEntries = new ArrayList<>(statsMap.entrySet());
        sortedEntries.sort((a, b) -> switch (sortMode) {
            case "COUNT_DESC" -> Integer.compare(b.getValue().count, a.getValue().count);
            case "AVG_DESC" -> b.getValue().getAverage().compareTo(a.getValue().getAverage());
            default -> b.getValue().totalAmount.compareTo(a.getValue().totalAmount);
        });

        System.out.println("\n[偵測到不重複類別 (Set)]：" + categorySet);
        System.out.println(">>> 全部分類統計彙整報表 (Map 分組統計結果) <<<");
        String sep = "------------------------------------------------------------------------";
        System.out.println(sep);
        System.out.printf("%s | %s | %s | %s | %s | %s%n",
                padRight("分類名稱", 12), padLeft("筆數", 5), padLeft("總金額", 10),
                padLeft("平均金額", 10), padLeft("佔比", 8), "視覺化分布");
        System.out.println(sep);

        for (Map.Entry<String, CategoryStats> entry : sortedEntries) {
            String cat = entry.getKey();
            CategoryStats st = entry.getValue();
            BigDecimal ratio = grandTotal.compareTo(BigDecimal.ZERO) == 0 ? BigDecimal.ZERO
                    : st.totalAmount.multiply(BigDecimal.valueOf(100))
                        .divide(grandTotal, 2, RoundingMode.HALF_UP);
            int barLen = ratio.divide(BigDecimal.valueOf(5), 0, RoundingMode.HALF_UP).intValue();
            String bar = "█".repeat(Math.max(1, Math.min(barLen, 16)));

            System.out.printf("%s | %s | %s | %s | %s | %s%n",
                    padRight(cat, 12),
                    padLeft(String.valueOf(st.count), 5),
                    padLeft(st.totalAmount.setScale(0, RoundingMode.HALF_UP).toString(), 10),
                    padLeft(st.getAverage().toString(), 10),
                    padLeft(ratio + "%", 8),
                    bar);
        }

        System.out.println(sep);
        BigDecimal totalAvg = grandTotal.divide(BigDecimal.valueOf(currentDataList.size()), 2, RoundingMode.HALF_UP);
        System.out.printf("%s | %s | %s | %s | %s%n",
                padRight("總計", 12),
                padLeft(String.valueOf(currentDataList.size()), 5),
                padLeft(grandTotal.setScale(0, RoundingMode.HALF_UP).toString(), 10),
                padLeft(totalAvg.toString(), 10),
                padLeft("100.00%", 8));
        System.out.println(sep);
    }

    // ==================== 3/4/5. 多維度篩選與 Stack Undo/Redo ====================
    private void handleFilterMenu() {
        if (currentDataList.isEmpty()) {
            System.out.println("[提示] 目前沒有資料可篩選。");
            return;
        }
        System.out.println("請選擇篩選方式：");
        System.out.println("  1. 依類別篩選");
        System.out.println("  2. 依金額區間篩選 (最小值 ~ 最大值)");
        System.out.println("  3. 依項目關鍵字模糊搜尋");
        System.out.print("選擇 > ");
        String mode = scanner.nextLine().trim();

        List<Record> filtered = new ArrayList<>();
        switch (mode) {
            case "1" -> {
                System.out.println("[目前可選類別]：" + categorySet);
                System.out.print("請輸入欲篩選的類別名稱 > ");
                String cat = scanner.nextLine().trim();
                for (Record r : currentDataList) {
                    if (r.getCategory().equalsIgnoreCase(cat)) filtered.add(r);
                }
            }
            case "2" -> {
                try {
                    System.out.print("最小金額 (直接 Enter 表示不限) > ");
                    String minStr = scanner.nextLine().trim();
                    System.out.print("最大金額 (直接 Enter 表示不限) > ");
                    String maxStr = scanner.nextLine().trim();
                    BigDecimal min = minStr.isEmpty() ? null : new BigDecimal(minStr);
                    BigDecimal max = maxStr.isEmpty() ? null : new BigDecimal(maxStr);
                    for (Record r : currentDataList) {
                        boolean ok = (min == null || r.getAmount().compareTo(min) >= 0)
                                  && (max == null || r.getAmount().compareTo(max) <= 0);
                        if (ok) filtered.add(r);
                    }
                } catch (NumberFormatException e) {
                    System.out.println("[錯誤] 金額格式不正確，請輸入數字。");
                    return;
                }
            }
            case "3" -> {
                System.out.print("請輸入項目關鍵字 > ");
                String kw = scanner.nextLine().trim().toLowerCase();
                for (Record r : currentDataList) {
                    if (r.getItemName().toLowerCase().contains(kw)) filtered.add(r);
                }
            }
            default -> {
                System.out.println("[提示] 無效的篩選方式。");
                return;
            }
        }

        if (filtered.isEmpty()) {
            System.out.println("[提示] 查無符合條件的資料，未變更目前狀態。");
            return;
        }
        pushState(filtered);
        System.out.printf("[篩選成功] 篩選出 %d 筆資料 (已將上一層狀態推入 Undo Stack)。%n", filtered.size());
    }

    /** 將當前資料狀態複本推入 Undo 堆疊，並清空 Redo 堆疊 */
    private void pushState(List<Record> nextState) {
        undoStack.push(new ArrayList<>(currentDataList));
        redoStack.clear();
        currentDataList = nextState;
    }

    private void handleUndoFilter() {
        if (undoStack.isEmpty()) {
            System.out.println("[提示] 目前已是最上層原始資料，無法再返回上一步。");
            return;
        }
        redoStack.push(new ArrayList<>(currentDataList));
        currentDataList = undoStack.pop();
        System.out.printf("[已復原 Undo] 已還原至上一層篩選結果，目前共 %d 筆資料。%n", currentDataList.size());
    }

    private void handleRedoFilter() {
        if (redoStack.isEmpty()) {
            System.out.println("[提示] 目前沒有可重做的步驟。");
            return;
        }
        undoStack.push(new ArrayList<>(currentDataList));
        currentDataList = redoStack.pop();
        System.out.printf("[已重做 Redo] 已前進至下一步篩選結果，目前共 %d 筆資料。%n", currentDataList.size());
    }

    // ==================== 6/7. Queue 批次任務排程 ====================
    private void handleAddBatchTask() {
        System.out.println("請選擇要加入 Queue 的任務類型：");
        System.out.println("  1. 顯示全部分類統計報表");
        System.out.println("  2. 依類別篩選資料");
        System.out.println("  3. 篩選金額 >= 門檻");
        System.out.println("  4. 匯出統計報表 CSV");
        System.out.print("輸入類型 > ");
        String t = scanner.nextLine().trim();

        switch (t) {
            case "1" -> taskQueue.offer(new BatchTask(BatchTask.Type.SHOW_REPORT, ""));
            case "2" -> {
                System.out.println("[目前類別]：" + categorySet);
                System.out.print("輸入類別名稱 > ");
                String cat = scanner.nextLine().trim();
                if (cat.isEmpty()) { System.out.println("[提示] 類別不可空白。"); return; }
                taskQueue.offer(new BatchTask(BatchTask.Type.FILTER_CATEGORY, cat));
            }
            case "3" -> {
                System.out.print("輸入最低金額門檻 > ");
                String amt = scanner.nextLine().trim();
                if (amt.isEmpty()) { System.out.println("[提示] 金額不可空白。"); return; }
                taskQueue.offer(new BatchTask(BatchTask.Type.FILTER_MIN_AMOUNT, amt));
            }
            case "4" -> {
                System.out.print("輸入輸出檔名 (例如 batch_report.csv) > ");
                String fn = scanner.nextLine().trim();
                taskQueue.offer(new BatchTask(BatchTask.Type.EXPORT_CSV, fn.isEmpty() ? "batch_report.csv" : fn));
            }
            default -> {
                System.out.println("[提示] 無效的任務類型。");
                return;
            }
        }
        System.out.println("[已排入 Queue] 目前待執行任務數：" + taskQueue.size());
    }

    private void handleExecuteBatchTasks() {
        if (taskQueue.isEmpty()) {
            System.out.println("[提示] 任務佇列目前為空。");
            return;
        }
        System.out.println(">>> 開始依序執行批次任務 (Queue FIFO) <<<");
        int step = 1;
        while (!taskQueue.isEmpty()) {
            BatchTask task = taskQueue.poll();
            System.out.printf("%n[執行第 %d 項] %s%n", step++, task);
            switch (task.type) {
                case SHOW_REPORT -> displaySummaryReport();
                case FILTER_CATEGORY -> {
                    List<Record> filtered = new ArrayList<>();
                    for (Record r : currentDataList) {
                        if (r.getCategory().equalsIgnoreCase(task.param)) filtered.add(r);
                    }
                    if (!filtered.isEmpty()) {
                        pushState(filtered);
                        System.out.println("[完成] 已篩選出 " + filtered.size() + " 筆。");
                    } else {
                        System.out.println("[略過] 找不到符合類別：" + task.param);
                    }
                }
                case FILTER_MIN_AMOUNT -> {
                    try {
                        BigDecimal min = new BigDecimal(task.param);
                        List<Record> filtered = new ArrayList<>();
                        for (Record r : currentDataList) {
                            if (r.getAmount().compareTo(min) >= 0) filtered.add(r);
                        }
                        if (!filtered.isEmpty()) {
                            pushState(filtered);
                            System.out.println("[完成] 已篩選出 " + filtered.size() + " 筆。");
                        } else {
                            System.out.println("[略過] 無符合金額 >= " + task.param + " 的資料。");
                        }
                    } catch (NumberFormatException e) {
                        System.out.println("[略過] 金額格式無效：" + task.param);
                    }
                }
                case EXPORT_CSV -> exportReportToCsv(task.param);
            }
        }
        System.out.println("\n[完成] 所有批次任務已執行完畢。");
    }

    // ==================== 8. 明細檢視 / 9. 匯出 CSV ====================
    private void displayDetailRecords() {
        if (currentDataList.isEmpty()) {
            System.out.println("[提示] 目前沒有資料可顯示。");
            return;
        }
        String sep = "------------------------------------------------------------------------";
        System.out.println(sep);
        System.out.printf("%s | %s | %s | %s%n",
                padRight("編號", 8), padRight("類別", 12), padRight("項目名稱", 28), padLeft("金額", 10));
        System.out.println(sep);
        for (Record r : currentDataList) {
            System.out.printf("%s | %s | %s | %s%n",
                    padRight(r.getId(), 8),
                    padRight(r.getCategory(), 12),
                    padRight(r.getItemName(), 28),
                    padLeft(r.getAmount().toString(), 10));
        }
        System.out.println(sep);
    }

    private void handleExportReportPrompt() {
        System.out.print("請輸入匯出 CSV 檔名 (直接 Enter 預設為 summary_report.csv): ");
        String name = scanner.nextLine().trim();
        exportReportToCsv(name.isEmpty() ? "summary_report.csv" : name);
    }

    private void exportReportToCsv(String filename) {
        if (currentDataList.isEmpty()) {
            System.out.println("[提示] 目前沒有資料可匯出。");
            return;
        }
        BigDecimal[] grandHolder = new BigDecimal[1];
        Map<String, CategoryStats> statsMap = computeCategoryStats(grandHolder);
        BigDecimal grandTotal = grandHolder[0];

        try (PrintWriter pw = new PrintWriter(new OutputStreamWriter(
                new FileOutputStream(filename), StandardCharsets.UTF_8))) {
            pw.write('\uFEFF'); // 加入 UTF-8 BOM 確保 Excel 直接開啟不亂碼
            pw.println("分類名稱,筆數,總金額,平均金額,佔比");
            for (Map.Entry<String, CategoryStats> e : statsMap.entrySet()) {
                CategoryStats st = e.getValue();
                BigDecimal ratio = grandTotal.compareTo(BigDecimal.ZERO) == 0 ? BigDecimal.ZERO
                        : st.totalAmount.multiply(BigDecimal.valueOf(100))
                            .divide(grandTotal, 2, RoundingMode.HALF_UP);
                pw.printf("%s,%d,%s,%s,%s%%%n",
                        e.getKey(), st.count, st.totalAmount, st.getAverage(), ratio);
            }
            System.out.println("[成功] 已匯出統計報表至：" + filename);
        } catch (IOException e) {
            System.out.println("[錯誤] 匯出失敗：" + e.getMessage());
        }
    }

    // ==================== 輔助排版工具 ====================
    private void pause() {
        System.out.print("\n請按 Enter 鍵返回主選單...");
        scanner.nextLine();
    }

    /** 計算中英混合字串於終端機的顯示寬度 (全形字計 2，半形字計 1) */
    private int displayWidth(String text) {
        int width = 0;
        for (char c : text.toCharArray()) {
            width += (c > 127) ? 2 : 1;
        }
        return width;
    }

    private String padRight(String text, int targetWidth) {
        return text + " ".repeat(Math.max(0, targetWidth - displayWidth(text)));
    }

    private String padLeft(String text, int targetWidth) {
        return " ".repeat(Math.max(0, targetWidth - displayWidth(text))) + text;
    }
}
