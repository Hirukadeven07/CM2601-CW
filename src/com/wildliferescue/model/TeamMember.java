package com.wildliferescue.model;

import com.wildliferescue.exception.InvalidTeamException;

public class TeamMember {

    private final String memberId;
    private final String name;
    private final String phone;

    public TeamMember(String memberId, String name, String phone) throws InvalidTeamException {
        if (memberId == null || memberId.isBlank() || name == null || name.isBlank()) {
            throw new InvalidTeamException("Team member ID and name are required.");
        }
        if (phone == null || !phone.trim().matches("\\+?\\d{9,15}")) {
            throw new InvalidTeamException("Invalid phone number for member " + name + ".");
        }
        this.memberId = memberId.trim();
        this.name = name.trim();
        this.phone = phone.trim();
    }

    public String getMemberId() {
        return memberId;
    }

    public String getName() {
        return name;
    }

    public String getPhone() {
        return phone;
    }

    @Override
    public String toString() {
        return name + " (" + phone + ")";
    }
}
