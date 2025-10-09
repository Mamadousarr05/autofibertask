package com.sonatel.autofibertask.model.dto;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SenpilproSubscriptionDto {

    private String legacyId;
    private String creationDate;
    private String phoneNumber;
    private String name;
    private String contactNumber;
    private String offer;
    private String customerSegment;
    private String loadingDate;
    private String status;
    private String customerAddress;
    private String validationDate;
    private String validationAuthor;
    private String zone;
    private String viacc;
    private String dateKro;
    private String commentaire1Rotl;
    private String motifCommentRotl;
    private String coper;
    private String subcontractTeamName;
    private String technicianName;
    private String tacheTechnicien;
    private String dateIntervention;
    private String dateRdv;
    private String statusMessage;
    private String messageGoPov;
    private Double customerLatitude;
    private Double customerLongitude;
    private Boolean paye;
}

