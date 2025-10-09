package com.sonatel.autofibertask.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;

import java.time.LocalDateTime;

@Entity
@Table(name = "avancement_tickets")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AvancementTicket {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @CreatedDate
    @Column(name = "date", nullable = false)
    private LocalDateTime date;

    @Column(name = "commentaire", nullable = false, length = 1000)
    private String commentaire;

    @Column(name = "user_action", length = 255)
    private String userAction;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "intervention_step_id", nullable = false)
    private InterventionStep interventionStep;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "intervention_id", nullable = false)
    private Intervention intervention;
}
