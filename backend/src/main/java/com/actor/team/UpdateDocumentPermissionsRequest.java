package com.actor.team;

public record UpdateDocumentPermissionsRequest(
        Boolean canUploadCompany,
        Boolean canUploadTeam,
        Boolean canUploadGroup
) {}
