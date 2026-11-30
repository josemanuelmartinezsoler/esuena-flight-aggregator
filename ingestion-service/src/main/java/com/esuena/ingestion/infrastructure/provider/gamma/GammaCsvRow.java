package com.esuena.ingestion.infrastructure.provider.gamma;

import java.util.Map;

final class GammaCsvRow {

    private static final String FIELD_SEPARATOR = ",";

    private final String[] fields;
    private final Map<String, Integer> columnIndexByName;

    private GammaCsvRow(String[] fields, Map<String, Integer> columnIndexByName) {
        this.fields = fields;
        this.columnIndexByName = columnIndexByName;
    }

    static GammaCsvRow split(String line, Map<String, Integer> columnIndexByName) {
        String[] fields = line.split(FIELD_SEPARATOR, -1);
        if (fields.length != columnIndexByName.size()) {
            throw new IllegalArgumentException(
                    "Expected " + columnIndexByName.size() + " columns but found " + fields.length);
        }
        return new GammaCsvRow(fields, columnIndexByName);
    }

    String value(String columnName) {
        Integer columnIndex = columnIndexByName.get(columnName);
        if (columnIndex == null) {
            throw new IllegalArgumentException("Columna desconocida: " + columnName);
        }
        return fields[columnIndex].trim();
    }
}
