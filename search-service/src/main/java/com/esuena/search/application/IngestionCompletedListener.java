package com.esuena.search.application;

import com.esuena.search.domain.status.ProviderStatusSnapshot;

public interface IngestionCompletedListener {

    void onIngestionCompleted(ProviderStatusSnapshot latestIngestion);
}
