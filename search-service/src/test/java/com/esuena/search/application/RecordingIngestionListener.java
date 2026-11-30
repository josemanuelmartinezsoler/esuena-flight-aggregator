package com.esuena.search.application;

import com.esuena.search.domain.status.ProviderStatusSnapshot;

import java.util.ArrayList;
import java.util.List;

public final class RecordingIngestionListener implements IngestionCompletedListener {

    private final List<ProviderStatusSnapshot> receivedIngestions = new ArrayList<>();

    @Override
    public void onIngestionCompleted(ProviderStatusSnapshot latestIngestion) {
        receivedIngestions.add(latestIngestion);
    }

    public List<ProviderStatusSnapshot> receivedIngestions() {
        return receivedIngestions;
    }
}
