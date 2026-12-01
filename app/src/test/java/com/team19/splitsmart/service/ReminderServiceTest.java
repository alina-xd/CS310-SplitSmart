package com.team19.splitsmart.service;

import com.team19.splitsmart.data.model.Group;
import com.team19.splitsmart.data.model.Reminder;
import com.team19.splitsmart.data.model.User;
import com.team19.splitsmart.data.repository.GroupRepository;
import com.team19.splitsmart.data.repository.ReminderRepository;
import com.team19.splitsmart.data.repository.TransactionRepository;
import com.team19.splitsmart.data.repository.UserRepository;
import com.team19.splitsmart.util.Callback;

import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.*;

public class ReminderServiceTest {
    private static final long NOW = 1764633600000L;

    private final List<Reminder> saved = new ArrayList<>();
    private Group group;
    private long balance;
    private ReminderService service;
    private int readUpdates;

    @Before
    public void setUp() {
        group = new Group("Trip", "", "alice");
        group.setGroupId("trip");
        group.addMember("bob");
        service = new ReminderService(
                new FakeReminders(),
                new GroupRepository(null) {
                    @Override
                    public void findById(String id, Callback<Group> callback) {
                        callback.onSuccess("trip".equals(id) ? group : null);
                    }
                },
                new UserRepository(null) {
                    @Override
                    public void findById(String id, Callback<User> callback) {
                        User alice = new User();
                        alice.setName("Alice");
                        callback.onSuccess(alice);
                    }
                },
                new BalanceService((TransactionRepository) null) {
                    @Override
                    public void getPairBalance(String groupId, String userId, String otherId,
                                               Callback<Long> callback) {
                        assertEquals("trip", groupId);
                        assertEquals("alice", userId);
                        assertEquals("bob", otherId);
                        callback.onSuccess(balance);
                    }
                },
                () -> NOW);
    }

    @Test
    public void sendReminder_rejectsSignedOutSenderAndSelf() {
        assertField("permission", send("trip", null, "bob"));
        assertField("member", send("trip", "alice", "alice"));
        assertTrue(saved.isEmpty());
    }

    @Test
    public void sendReminder_rejectsMissingGroupOrNonMember() {
        assertTrue(send("missing", "alice", "bob").error instanceof IllegalStateException);
        assertField("member", send("trip", "alice", "carol"));
        assertField("member", send("trip", "carol", "bob"));
        assertTrue(saved.isEmpty());
    }

    @Test
    public void sendReminder_rejectsWhenRecipientOwesNothing() {
        assertField("amount", send("trip", "alice", "bob"));
        balance = -500;
        assertField("amount", send("trip", "alice", "bob"));
        assertTrue(saved.isEmpty());
    }

    @Test
    public void sendReminder_savesCurrentDebtOnce() {
        balance = 1500;
        Result<Reminder> first = send("trip", "alice", "bob");
        assertNull(first.error);
        Reminder reminder = first.value;
        assertSame(saved.get(0), reminder);
        assertEquals("1", reminder.getId());
        assertEquals("trip", reminder.getGroupId());
        assertEquals("Trip", reminder.getGroupName());
        assertEquals("alice", reminder.getSenderId());
        assertEquals("Alice", reminder.getSenderName());
        assertEquals("bob", reminder.getRecipientId());
        assertEquals(1500, reminder.getAmountCents());
        assertEquals(NOW, reminder.getCreatedAt());
        assertFalse(reminder.isRead());

        assertField("duplicate", send("trip", "alice", "bob"));
        assertEquals(1, saved.size());

        reminder.setRead(true);
        assertNull(send("trip", "alice", "bob").error);
        assertEquals(2, saved.size());

        balance = 1000;
        assertEquals(1000, send("trip", "alice", "bob").value.getAmountCents());
        assertEquals(3, saved.size());
    }

    @Test
    public void setRead_onlyRecipientCanChange() {
        balance = 1500;
        Reminder reminder = send("trip", "alice", "bob").value;
        String id = reminder.getId();

        assertField("permission", setRead(id, "alice", true));
        assertField("permission", setRead(id, null, true));
        assertEquals(0, readUpdates);
        assertFalse(reminder.isRead());

        assertNull(setRead(id, "bob", true).error);
        assertEquals(1, readUpdates);
        assertTrue(reminder.isRead());
        assertNull(setRead(id, "bob", false).error);
        assertEquals(2, readUpdates);
        assertFalse(reminder.isRead());

        assertTrue(setRead("missing", "bob", true).error instanceof IllegalStateException);
        assertEquals(2, readUpdates);
    }

    private Result<Void> setRead(String id, String userId, boolean read) {
        Result<Void> result = new Result<>();
        service.setRead(id, userId, read, result);
        return result;
    }

    private Result<Reminder> send(String groupId, String senderId, String recipientId) {
        Result<Reminder> result = new Result<>();
        service.sendReminder(groupId, senderId, recipientId, result);
        return result;
    }

    private static void assertField(String field, Result<?> result) {
        assertTrue(String.valueOf(result.error), result.error instanceof ValidationException);
        assertEquals(field, ((ValidationException) result.error).getField());
    }

    private class FakeReminders extends ReminderRepository {
        FakeReminders() {
            super(null);
        }

        @Override
        public void findBetween(String groupId, String senderId, String recipientId,
                                Callback<List<Reminder>> callback) {
            assertEquals("trip", groupId);
            assertEquals("alice", senderId);
            assertEquals("bob", recipientId);
            callback.onSuccess(saved);
        }

        @Override
        public void save(Reminder reminder, Callback<Reminder> callback) {
            reminder.setId(String.valueOf(saved.size() + 1));
            saved.add(reminder);
            callback.onSuccess(reminder);
        }

        @Override
        public void findById(String id, Callback<Reminder> callback) {
            callback.onSuccess(saved.stream().filter(reminder -> id.equals(reminder.getId()))
                    .findFirst().orElse(null));
        }

        @Override
        public void setRead(String id, boolean read, Callback<Void> callback) {
            Reminder reminder = saved.stream().filter(item -> id.equals(item.getId()))
                    .findFirst().orElseThrow(AssertionError::new);
            reminder.setRead(read);
            readUpdates++;
            callback.onSuccess(null);
        }
    }

    private static class Result<T> implements Callback<T> {
        T value;
        Exception error;

        @Override
        public void onSuccess(T value) {
            this.value = value;
        }

        @Override
        public void onFailure(Exception error) {
            this.error = error;
        }
    }
}
