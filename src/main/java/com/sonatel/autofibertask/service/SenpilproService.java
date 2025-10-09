package com.sonatel.autofibertask.service;

import com.sonatel.autofibertask.model.Intervention;
import com.sonatel.autofibertask.model.dto.SenpilproSubscriptionDto;

public interface SenpilproService {
    public void create(Intervention intervention);
    public void affecter(Intervention intervention);
    public SenpilproSubscriptionDto getSubscription(String ndem);
}
