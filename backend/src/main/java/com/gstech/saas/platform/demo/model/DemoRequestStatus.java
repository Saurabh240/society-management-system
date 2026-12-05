package com.gstech.saas.platform.demo.model;

public enum DemoRequestStatus {
    NEW,           // just submitted
    CONTACTED,     // an employee reached out / a demo date was agreed
    DEMO_CREATED,  // approved: demo account with test data is live
    EXPIRED,       // demo period over: test data deleted, account disabled
    CLOSED         // declined / no longer interested
}
