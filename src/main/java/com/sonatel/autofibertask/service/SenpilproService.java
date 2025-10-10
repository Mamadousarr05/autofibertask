package com.sonatel.autofibertask.service;

import com.sonatel.autofibertask.model.Intervention;
import com.sonatel.autofibertask.model.dto.SenpilproSubscriptionDto;
import com.sonatel.autofibertask.model.dto.SyncResultDto;

import java.util.Optional;

public interface SenpilproService {
    public SyncResultDto create(Intervention intervention);
    public Optional<SenpilproSubscriptionDto>  affecter(Intervention intervention);
    public SenpilproSubscriptionDto getSubscription(String ndem);
}
