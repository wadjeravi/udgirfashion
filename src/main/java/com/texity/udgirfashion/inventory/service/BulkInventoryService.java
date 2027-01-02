package com.texity.udgirfashion.inventory.service;

import com.texity.udgirfashion.catalog.service.ProductAccess;
import com.texity.udgirfashion.catalog.service.StockEditor;
import com.texity.udgirfashion.common.exception.BusinessException;
import com.texity.udgirfashion.common.security.CurrentUser;
import com.texity.udgirfashion.inventory.dto.BulkStockRequest;
import com.texity.udgirfashion.inventory.dto.BulkStockResult;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Bulk stock and price updates from JSON or CSV. Each row runs in its own transaction, so the result
 * lists every row as UPDATED, UNCHANGED or FAILED with a reason.
 */
@Service
public class BulkInventoryService {

    public static final int MAX_ROWS = 500;
    private static final long MAX_CSV_BYTES = 1024 * 1024;

    private record Row(int rowNo, String sku, Integer stockQty, BigDecimal sellingPrice, String error) {
    }

    private final ProductAccess access;
    private final StockEditor editor;
    private final TransactionTemplate perRow;

    public BulkInventoryService(ProductAccess access, StockEditor editor, PlatformTransactionManager txManager) {
        this.access = access;
        this.editor = editor;
        this.perRow = new TransactionTemplate(txManager);
        this.perRow.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    public BulkStockResult applyJson(CurrentUser user, BulkStockRequest req) {
        List<Row> rows = new ArrayList<>();
        for (int i = 0; i < req.items().size(); i++) {
            BulkStockRequest.Item item = req.items().get(i);
            rows.add(new Row(i + 1, item.sku().trim(), item.stockQty(), item.sellingPrice(), null));
        }
        return apply(user, rows);
    }

    /** Columns (header row required, any order, any case): sku, stockQty, and optionally sellingPrice. */
    public BulkStockResult applyCsv(CurrentUser user, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw BusinessException.invalid("file", "EMPTY_FILE", "The file is empty");
        }
        if (file.getSize() > MAX_CSV_BYTES) {
            throw BusinessException.invalid("file", "FILE_TOO_LARGE", "The CSV can be at most 1 MB");
        }
        return apply(user, parseCsv(file));
    }

    private BulkStockResult apply(CurrentUser user, List<Row> rows) {
        long merchantId = access.requireActiveMerchant(user);
        Map<String, Integer> skuCount = new HashMap<>();
        rows.stream().filter(r -> r.sku() != null).forEach(r -> skuCount.merge(r.sku().toLowerCase(Locale.ROOT), 1, Integer::sum));
        List<BulkStockResult.Row> results = new ArrayList<>();
        for (Row row : rows) {
            if (row.error() != null) {
                results.add(new BulkStockResult.Row(row.rowNo(), row.sku(), "FAILED", "VALIDATION_FAILED", row.error()));
            } else if (skuCount.get(row.sku().toLowerCase(Locale.ROOT)) > 1) {
                results.add(new BulkStockResult.Row(row.rowNo(), row.sku(), "FAILED", "DUPLICATE_ROW",
                        "This SKU appears more than once in the file, so none of its rows were applied"));
            } else {
                results.add(applyRow(user, merchantId, row));
            }
        }
        int updated = (int) results.stream().filter(r -> r.status().equals("UPDATED")).count();
        int failed = (int) results.stream().filter(r -> r.status().equals("FAILED")).count();
        return new BulkStockResult(results.size(), updated, failed, results);
    }

    private BulkStockResult.Row applyRow(CurrentUser user, long merchantId, Row row) {
        try {
            Boolean changed = perRow.execute(tx -> editor.setBySku(user, merchantId, row.sku(), row.stockQty(), row.sellingPrice()));
            return new BulkStockResult.Row(row.rowNo(), row.sku(), Boolean.TRUE.equals(changed) ? "UPDATED" : "UNCHANGED", null, null);
        } catch (BusinessException e) {
            String message = e.details().isEmpty() ? e.getMessage() : e.details().getFirst().message();
            return new BulkStockResult.Row(row.rowNo(), row.sku(), "FAILED", e.code().name(), message);
        }
    }

    private static List<Row> parseCsv(MultipartFile file) {
        String text;
        try {
            text = new String(file.getBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        if (text.startsWith("\uFEFF")) {
            text = text.substring(1); // Excel's "CSV UTF-8" adds a byte order mark
        }
        CSVFormat format = CSVFormat.DEFAULT.builder()
                .setHeader().setSkipHeaderRecord(true).setIgnoreHeaderCase(true)
                .setIgnoreEmptyLines(true).setTrim(true).setAllowMissingColumnNames(true).get();
        List<Row> rows = new ArrayList<>();
        try (CSVParser parser = CSVParser.parse(new StringReader(text), format)) {
            Map<String, Integer> header = parser.getHeaderMap();
            String skuCol = column(header, "sku");
            String stockCol = column(header, "stockqty");
            String priceCol = column(header, "sellingprice");
            if (skuCol == null || stockCol == null) {
                throw BusinessException.invalid("file", "MISSING_COLUMNS", "The first row must name the columns: sku, stockQty (and optionally sellingPrice)");
            }
            for (CSVRecord rec : parser) {
                if (rows.size() >= MAX_ROWS) {
                    throw BusinessException.invalid("file", "TOO_MANY_ROWS", "At most " + MAX_ROWS + " rows per file");
                }
                rows.add(toRow((int) rec.getRecordNumber() + 1, value(rec, skuCol), value(rec, stockCol), value(rec, priceCol)));
            }
        } catch (IOException | IllegalArgumentException | IllegalStateException | UncheckedIOException e) {
            throw BusinessException.invalid("file", "INVALID_CSV", "The file is not a valid CSV");
        }
        if (rows.isEmpty()) {
            throw BusinessException.invalid("file", "EMPTY_FILE", "The file has no data rows");
        }
        return rows;
    }

    private static Row toRow(int line, String sku, String stock, String price) {
        if (sku == null || sku.isBlank()) {
            return new Row(line, sku, null, null, "sku is empty");
        }
        Integer stockQty;
        try {
            stockQty = Integer.valueOf(stock);
        } catch (NumberFormatException | NullPointerException e) {
            return new Row(line, sku, null, null, "stockQty must be a whole number");
        }
        if (stockQty < 0 || stockQty > 1_000_000) {
            return new Row(line, sku, null, null, "stockQty must be between 0 and 1000000");
        }
        BigDecimal sellingPrice = null;
        if (price != null && !price.isBlank()) {
            try {
                sellingPrice = new BigDecimal(price);
            } catch (NumberFormatException e) {
                return new Row(line, sku, null, null, "sellingPrice must be a number");
            }
            if (sellingPrice.signum() <= 0 || sellingPrice.scale() > 2) {
                return new Row(line, sku, null, null, "sellingPrice must be above 0 with at most 2 decimals");
            }
        }
        return new Row(line, sku, stockQty, sellingPrice, null);
    }

    private static String column(Map<String, Integer> header, String wanted) {
        return header.keySet().stream().filter(h -> h != null && h.replace("_", "").equalsIgnoreCase(wanted)).findFirst().orElse(null);
    }

    private static String value(CSVRecord rec, String column) {
        return column == null || !rec.isMapped(column) || !rec.isSet(column) ? null : rec.get(column);
    }
}
