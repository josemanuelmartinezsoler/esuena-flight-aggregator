package com.esuena.search.domain.model;

import java.util.ArrayList;
import java.util.List;

public record SearchPage(List<ItinerarySummary> items, PageCursor nextCursor) {

    public SearchPage {
        items = List.copyOf(items);
    }

    public static SearchPage fromRowsReadWithOneExtra(List<ItinerarySummary> rowsReadWithOneExtra, int limit) {
        if (rowsReadWithOneExtra.size() <= limit) {
            return lastPage(rowsReadWithOneExtra);
        }
        List<ItinerarySummary> itemsOfThisPage = new ArrayList<>(rowsReadWithOneExtra.subList(0, limit));
        ItinerarySummary lastItemOfThisPage = itemsOfThisPage.get(itemsOfThisPage.size() - 1);
        return new SearchPage(itemsOfThisPage, PageCursor.after(lastItemOfThisPage));
    }

    public static SearchPage lastPage(List<ItinerarySummary> items) {
        return new SearchPage(items, null);
    }

    public boolean hasNextPage() {
        return nextCursor != null;
    }

    public int count() {
        return items.size();
    }
}
