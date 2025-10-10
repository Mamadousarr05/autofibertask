package com.sonatel.autofibertask.service;

import com.sonatel.autofibertask.model.Intervention;
import org.quartz.SchedulerException;

import java.util.Map;

public interface InterventionService {

    public void processIntervention(Map<String, Object> source);
    public void plannifierAffectation(Intervention intervention) throws SchedulerException;
}
