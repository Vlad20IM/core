package da.gov.ru.db;

import lombok.extern.slf4j.Slf4j;
import org.jooq.*;
import org.jooq.conf.ParamType;
import org.jooq.impl.DefaultExecuteListener;

import java.util.*;

@Slf4j
public class LoggingExecuteListener extends DefaultExecuteListener {

    private static final int PADDING = 2;

    private String sql;
    private String[] columnNames;
    private final List<String[]> rows = new ArrayList<>();

    /** Сохраняет SQL перед выполнением */
    @Override
    public void executeStart(ExecuteContext ctx) {
        sql = ctx.query() != null ? ctx.query().getSQL(ParamType.INLINED) : ctx.sql();
        log.debug("Запрос SQL: {}", sql);
    }

    /** Собирает каждую строку результата */
    @Override
    public void recordEnd(ExecuteContext ctx) {
        Field<?>[] fields = ctx.record().fields();
        if (columnNames == null) {
            columnNames = Arrays.stream(fields).map(Field::getName).toArray(String[]::new);
        }
        rows.add(Arrays.stream(fields).map(field -> {
            Object value = ctx.record().get(field);
            return value == null ? "" : value.toString();
        }).toArray(String[]::new));
    }

    /** Выводит SQL + таблицу (для SELECT) или кол-во строк (для DML) */
    @Override
    public void end(ExecuteContext ctx) {
        if (!rows.isEmpty()) {
            int[] columnWidths = new int[columnNames.length];
            for (int i = 0; i < columnNames.length; i++) {
                columnWidths[i] = columnNames[i].length();
            }
            for (String[] row : rows) {
                for (int i = 0; i < row.length; i++) {
                    columnWidths[i] = Math.max(columnWidths[i], row[i].length());
                }
            }

            String separator = "+" + Arrays.stream(columnWidths)
                    .mapToObj(width -> "-".repeat(width + PADDING * 2))
                    .collect(java.util.stream.Collectors.joining("+")) + "+";

            StringBuilder table = new StringBuilder(separator);
            table.append("\n").append(formatRow(columnNames, columnWidths)).append("\n").append(separator);
            for (String[] row : rows) {
                table.append("\n").append(formatRow(row, columnWidths));
            }
            table.append("\n").append(separator);
            log.info("SQL: {}\n{}", sql, table);
        } else if (ctx.rows() >= 0) {
            log.info("SQL: {}\nЗатронуто строк: {}", sql, ctx.rows());
        }
        rows.clear();
        columnNames = null;
    }

    /** Логирует SQL + ошибку */
    @Override
    public void exception(ExecuteContext ctx) {
        log.error("Ошибка SQL: {}", ctx.query() != null ? ctx.query().getSQL(ParamType.INLINED) : ctx.sql(), ctx.exception());
    }

    /** Форматирует одну строку таблицы: | val1 | val2 | */
    private static String formatRow(String[] values, int[] widths) {
        StringBuilder sb = new StringBuilder("|");
        for (int i = 0; i < values.length; i++) {
            sb.append(" ".repeat(PADDING))
              .append(String.format("%-" + widths[i] + "s", values[i]))
              .append(" ".repeat(PADDING)).append("|");
        }
        return sb.toString();
    }
}
