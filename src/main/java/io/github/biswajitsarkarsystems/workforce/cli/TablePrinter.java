package io.github.biswajitsarkarsystems.workforce.cli;

import java.util.List;

public final class TablePrinter {

    private TablePrinter() {
    }

    public static void printBanner(String title) {
        int width = Math.max(title.length() + 6, 72);
        String line = "=".repeat(width);
        System.out.println();
        System.out.println(line);
        System.out.println("  " + title);
        System.out.println(line);
    }

    public static void printTable(String title, List<String> headers, List<List<String>> rows) {
        System.out.println();
        System.out.println(">> " + title);

        int cols = headers.size();
        int[] widths = new int[cols];
        for (int c = 0; c < cols; c++) {
            widths[c] = headers.get(c).length();
        }
        for (List<String> row : rows) {
            for (int c = 0; c < cols && c < row.size(); c++) {
                String val = safe(row.get(c));
                if (val.length() > widths[c]) {
                    widths[c] = val.length();
                }
            }
        }

        String separator = buildSeparator(widths);
        System.out.println(separator);
        System.out.println(formatRow(headers, widths));
        System.out.println(separator);

        if (rows.isEmpty()) {
            System.out.println("| (No records found)");
        } else {
            for (List<String> row : rows) {
                System.out.println(formatRow(row, widths));
            }
        }
        System.out.println(separator);
    }

    private static String buildSeparator(int[] widths) {
        StringBuilder sb = new StringBuilder("+");
        for (int w : widths) {
            sb.append("-".repeat(w + 2)).append("+");
        }
        return sb.toString();
    }

    private static String formatRow(List<String> cells, int[] widths) {
        StringBuilder sb = new StringBuilder("|");
        for (int c = 0; c < widths.length; c++) {
            String val = c < cells.size() ? safe(cells.get(c)) : "";
            sb.append(" ")
                    .append(val)
                    .append(" ".repeat(Math.max(0, widths[c] - val.length())))
                    .append(" |");
        }
        return sb.toString();
    }

    private static String safe(String value) {
        return value == null ? "-" : value;
    }
}