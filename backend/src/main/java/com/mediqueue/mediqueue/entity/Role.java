package com.mediqueue.mediqueue.entity;

public enum Role {
    PATIENT,
    DOCTOR,
    RECEPTIONIST,
    ADMIN,
    LAB_STAFF,
    PHARMACY_STAFF;

    public boolean isStaff() {
        return this != PATIENT;
    }
}
