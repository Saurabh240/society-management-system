package com.gstech.saas.tasks.model;

/** Every notification a user can choose a delivery channel for (the Notification Settings screen). */
public enum NotificationKey {
    TASK_ASSIGNED("Task Notifications", "Task Assigned to Me", "When a task is assigned to you", NotificationChannel.EMAIL),
    TASK_DUE_SOON("Task Notifications", "Task Due Soon", "24 hours before an assigned task is due", NotificationChannel.EMAIL),
    TASK_COMPLETED("Task Notifications", "Task Completed", "When a task you created is completed", NotificationChannel.NONE),
    TASK_OVERDUE("Task Notifications", "Task Overdue", "When an assigned task becomes overdue", NotificationChannel.EMAIL),

    ONLINE_PAYMENT_RECEIVED("Payment Notifications", "Online Payment Received", "When a homeowner makes an online payment", NotificationChannel.EMAIL),
    PAYMENT_FAILED("Payment Notifications", "Payment Failed", "When a payment fails or is declined", NotificationChannel.EMAIL),
    REFUND_PROCESSED("Payment Notifications", "Refund Processed", "When a refund is processed", NotificationChannel.EMAIL),

    INVOICE_CREATED("Invoice Notifications", "Invoice Created for Homeowner", "When a new invoice is created", NotificationChannel.EMAIL),
    INVOICE_PAID("Invoice Notifications", "Invoice Paid", "When an invoice is paid in full", NotificationChannel.EMAIL),
    INVOICE_OVERDUE("Invoice Notifications", "Invoice Overdue", "When an invoice becomes overdue", NotificationChannel.EMAIL),

    NEW_MESSAGE("Communication Notifications", "New Message Received", "When you receive a new message", NotificationChannel.EMAIL),
    MASS_EMAIL_SENT("Communication Notifications", "Mass Email Sent", "When a mass email campaign is sent", NotificationChannel.NONE),

    MAINTENANCE_CREATED("Maintenance Notifications", "Maintenance Request Created", "When a new maintenance request is submitted", NotificationChannel.EMAIL),
    MAINTENANCE_COMPLETED("Maintenance Notifications", "Maintenance Request Completed", "When a maintenance request is completed", NotificationChannel.EMAIL),

    NEW_USER_REGISTERED("System Notifications", "New User Registered", "When a new user registers", NotificationChannel.EMAIL),
    SYSTEM_ERRORS("System Notifications", "System Errors", "When critical system errors occur", NotificationChannel.EMAIL),
    BACKUP_COMPLETED("System Notifications", "Backup Completed", "When scheduled backups complete", NotificationChannel.NONE);

    public final String group;
    public final String label;
    public final String description;
    public final NotificationChannel defaultChannel;

    NotificationKey(String group, String label, String description, NotificationChannel defaultChannel) {
        this.group = group;
        this.label = label;
        this.description = description;
        this.defaultChannel = defaultChannel;
    }
}
