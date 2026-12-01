package com.team19.splitsmart.service;

import com.team19.splitsmart.data.model.Reminder;
import com.team19.splitsmart.data.model.User;
import com.team19.splitsmart.data.repository.GroupRepository;
import com.team19.splitsmart.data.repository.ReminderRepository;
import com.team19.splitsmart.data.repository.UserRepository;
import com.team19.splitsmart.util.Callback;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/** Creates in-app reminders using the current balance between two group members. */
public class ReminderService {
    private final ReminderRepository reminderRepo;
    private final GroupRepository groupRepo;
    private final UserRepository userRepo;
    private final BalanceService balanceService;
    private final LongSupplier clock;
    private final Supplier<String> currentUserId;

    public ReminderService() {
        this(new ReminderRepository(), new GroupRepository(), new UserRepository(),
                new BalanceService(), System::currentTimeMillis, new AuthService()::getCurrentUserId);
    }

    public ReminderService(ReminderRepository reminderRepo, GroupRepository groupRepo,
                           UserRepository userRepo, BalanceService balanceService, LongSupplier clock) {
        this(reminderRepo, groupRepo, userRepo, balanceService, clock, null);
    }

    private ReminderService(ReminderRepository reminderRepo, GroupRepository groupRepo,
                            UserRepository userRepo, BalanceService balanceService, LongSupplier clock,
                            Supplier<String> currentUserId) {
        this.reminderRepo = reminderRepo;
        this.groupRepo = groupRepo;
        this.userRepo = userRepo;
        this.balanceService = balanceService;
        this.clock = clock;
        this.currentUserId = currentUserId;
    }

    public void sendReminder(String groupId, String senderId, String recipientId,
                             Callback<Reminder> callback) {
        if (senderId == null || (currentUserId != null && !senderId.equals(currentUserId.get()))) {
            callback.onFailure(new ValidationException("permission", "Sign in to send a reminder"));
            return;
        }
        if (senderId.equals(recipientId)) {
            callback.onFailure(new ValidationException("member", "You can't send a reminder to yourself"));
            return;
        }
        groupRepo.findById(groupId, then(callback, group -> {
            if (group == null) {
                callback.onFailure(new IllegalStateException("This group no longer exists"));
            } else if (!group.hasMember(senderId) || !group.hasMember(recipientId)) {
                callback.onFailure(new ValidationException("member", "Both people must be members of this group"));
            } else {
                balanceService.getPairBalance(groupId, senderId, recipientId, then(callback, amount -> {
                    if (amount <= 0) {
                        callback.onFailure(new ValidationException("amount", "This member doesn't owe you anything"));
                        return;
                    }
                    reminderRepo.findBetween(groupId, senderId, recipientId, then(callback, reminders ->
                            saveUnlessDuplicate(groupId, group.getName(), senderId, recipientId,
                                    amount, reminders, callback)));
                }));
            }
        }));
    }

    private void saveUnlessDuplicate(String groupId, String groupName, String senderId,
                                     String recipientId, long amount, List<Reminder> reminders,
                                     Callback<Reminder> callback) {
        for (Reminder reminder : reminders) {
            if (!reminder.isRead() && reminder.getAmountCents() == amount) {
                callback.onFailure(new ValidationException("duplicate",
                        "You already reminded this member about this amount"));
                return;
            }
        }
        userRepo.findById(senderId, then(callback, user -> reminderRepo.save(
                newReminder(groupId, groupName, senderId, recipientId, amount, user), callback)));
    }

    private Reminder newReminder(String groupId, String groupName, String senderId,
                                 String recipientId, long amount, User sender) {
        Reminder reminder = new Reminder();
        reminder.setGroupId(groupId);
        reminder.setGroupName(groupName);
        reminder.setSenderId(senderId);
        reminder.setSenderName(sender == null ? "Someone" : sender.getName());
        reminder.setRecipientId(recipientId);
        reminder.setAmountCents(amount);
        reminder.setCreatedAt(clock.getAsLong());
        reminder.setRead(false);
        return reminder;
    }

    private static <T> Callback<T> then(Callback<?> outer, Consumer<T> success) {
        return new Callback<T>() {
            @Override
            public void onSuccess(T value) {
                success.accept(value);
            }

            @Override
            public void onFailure(Exception error) {
                outer.onFailure(error);
            }
        };
    }
}
