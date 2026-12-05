package com.gstech.saas.tasks.service;

import com.gstech.saas.tasks.model.NotificationKey;
import com.gstech.saas.tasks.model.RecurringTask;
import com.gstech.saas.tasks.model.Task;
import com.gstech.saas.tasks.model.TaskStatus;
import com.gstech.saas.tasks.repository.RecurringTaskRepository;
import com.gstech.saas.tasks.repository.TaskRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/** Daily: creates tasks from recurring tasks, then sends the "due soon" and "overdue" notifications. */
@Component
@RequiredArgsConstructor
@Slf4j
public class TaskJob {

    private final RecurringTaskRepository recurringRepository;
    private final RecurringTaskService recurringService;
    private final TaskRepository taskRepository;
    private final NotificationService notifications;

    @Scheduled(cron = "0 0 6 * * *")
    public void run() {
        LocalDate today = LocalDate.now();

        for (RecurringTask rt : recurringRepository.findByActiveTrueAndNextRunDateLessThanEqual(today)) {
            try {
                int n = recurringService.generateDue(rt.getId(), today);
                if (n > 0) log.info("Recurring task {} (tenant {}): {} task(s) created", rt.getId(), rt.getTenantId(), n);
            } catch (Exception e) {
                log.error("Recurring task {} failed: {}", rt.getId(), e.getMessage(), e);
            }
        }

        notifyDue(today);
    }

    public void notifyDue(LocalDate today) {
        LocalDate tomorrow = today.plusDays(1);
        for (Task t : taskRepository.findOpenDueUntil(TaskStatus.COMPLETED, tomorrow)) {
            try {
                if (t.getDueDate().isBefore(today)) {
                    if (!t.isOverdueNotified()) {
                        notifications.notifyUser(t.getTenantId(), t.getAssignedToUserId(), NotificationKey.TASK_OVERDUE,
                                "Task overdue: " + t.getTitle(),
                                "The task \"" + t.getTitle() + "\" was due on " + t.getDueDate() + " and is still open.");
                        t.setOverdueNotified(true);
                        t.setDueSoonNotified(true);
                    }
                } else if (!t.isDueSoonNotified()) {
                    notifications.notifyUser(t.getTenantId(), t.getAssignedToUserId(), NotificationKey.TASK_DUE_SOON,
                            "Task due soon: " + t.getTitle(),
                            "The task \"" + t.getTitle() + "\" is due on " + t.getDueDate() + ".");
                    t.setDueSoonNotified(true);
                }
                taskRepository.save(t);
            } catch (Exception e) {
                log.warn("Notification for task {} failed: {}", t.getId(), e.getMessage());
            }
        }
    }
}
