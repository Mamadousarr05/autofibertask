package com.sonatel.autofibertask.service;

import com.sonatel.autofibertask.model.Intervention;
import com.sonatel.autofibertask.model.dto.SenpilproSubscriptionDto;
import com.sonatel.autofibertask.model.dto.SyncResultDto;

import java.util.Optional;

public interface SenpilproService {
    public Intervention create(Intervention intervention);
    public Optional<Intervention>  affecter(Intervention intervention);
    public Intervention getIntervention(String ndem);
}
