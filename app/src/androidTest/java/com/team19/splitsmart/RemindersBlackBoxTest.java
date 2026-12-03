package com.team19.splitsmart;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.hasChildCount;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.isEnabled;
import static androidx.test.espresso.matcher.ViewMatchers.withContentDescription;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;

import static org.hamcrest.Matchers.startsWith;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Intent;
import android.os.SystemClock;
import android.view.View;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.WriteBatch;
import com.team19.splitsmart.data.model.Category;
import com.team19.splitsmart.data.model.Expense;
import com.team19.splitsmart.data.model.Group;
import com.team19.splitsmart.data.model.Settlement;
import com.team19.splitsmart.data.model.SplitMethod;
import com.team19.splitsmart.data.model.User;
import com.team19.splitsmart.data.repository.FirestorePaths;
import com.team19.splitsmart.service.AuthService;
import com.team19.splitsmart.service.ExpenseService;
import com.team19.splitsmart.service.GroupService;
import com.team19.splitsmart.service.SettlementService;
import com.team19.splitsmart.ui.Extras;
import com.team19.splitsmart.ui.reminder.RemindersActivity;
import com.team19.splitsmart.ui.summary.BalanceActivity;
import com.team19.splitsmart.util.Callback;

import org.hamcrest.Matcher;
import org.hamcrest.Matchers;
import org.junit.After;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

@RunWith(AndroidJUnit4.class)
public class RemindersBlackBoxTest {
    private static final String PASSWORD = "test-password-310";
    private static final String[] NAMES = {"Alice", "Bob", "Carol", "Eve"};
    private static final int ALICE = 0, BOB = 1, CAROL = 2, EVE = 3;
    private static final List<User> users = new ArrayList<>();
    private static final AuthService auth = new AuthService();

    private final GroupService groups = new GroupService();
    private final ExpenseService expenses = new ExpenseService();
    private final SettlementService settlements = new SettlementService();
    private Group group;

    @BeforeClass
    public static void registerUsers() throws Exception {
        assertEquals("Tests must use the local emulator, not the shared database",
                "10.0.2.2:8080", FirebaseFirestore.getInstance().getFirestoreSettings().getHost());
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        long idBase = 1000000000L + Math.floorMod(System.currentTimeMillis() + 8989, 8000000000L);
        for (int i = 0; i < NAMES.length; i++) {
            final int index = i;
            users.add(RemindersBlackBoxTest.<User>await(cb -> auth.register(NAMES[index], "reminders-" + suffix + "-" + index + "@usc.edu",
                    String.valueOf(idBase + index), PASSWORD, cb)));
        }
    }

    @Before
    public void setUp() throws Exception {
        logIn(ALICE);
        group = RemindersBlackBoxTest.<Group>await(cb -> groups.createGroup("Reminders test", "Black-box tests", uid(ALICE), cb));
        for (int i = BOB; i <= CAROL; i++) {
            final int index = i;
            RemindersBlackBoxTest.<Void>await(cb -> groups.addMember(group.getGroupId(), users.get(index).getUscEmail(), uid(ALICE), cb));
        }
        // Data for every test: Alice records a $30.00 equal-split expense paid by Alice for Alice, Bob and Carol
        logIn(ALICE);
        Expense e = new Expense();
        e.setGroupId(group.getGroupId());
        e.setCreatorId(uid(ALICE));
        e.setPayerId(uid(ALICE));
        e.setTitle("Dinner");
        e.setAmountCents(3000);
        e.setCategory(Category.FOOD);
        e.setSplitMethod(SplitMethod.EQUAL);
        Map<String, Double> people = new LinkedHashMap<>();
        people.put(uid(ALICE), 0.0);
        people.put(uid(BOB), 0.0);
        people.put(uid(CAROL), 0.0);
        e.setShares(expenses.previewShares(3000, SplitMethod.EQUAL, people));
        RemindersBlackBoxTest.<Void>await(cb -> expenses.createExpense(e, cb));
    }

    @After
    public void tearDown() throws Exception {
        if (group != null) {
            logIn(ALICE);
            try {
                deleteTestReminders();
            } finally {
                RemindersBlackBoxTest.<Void>await(cb -> groups.deleteGroup(group.getGroupId(), uid(ALICE), cb));
            }
        }
    }

    private void deleteTestReminders() throws Exception {
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        QuerySnapshot reminders = Tasks.await(db.collection(FirestorePaths.REMINDERS)
                .whereEqualTo("groupId", group.getGroupId()).get(), 25, TimeUnit.SECONDS);
        if (reminders.isEmpty()) return;
        WriteBatch batch = db.batch();
        for (DocumentSnapshot reminder : reminders.getDocuments()) {
            batch.delete(reminder.getReference());
        }
        Tasks.await(batch.commit(), 25, TimeUnit.SECONDS);
    }

    @Test
    public void remindButton_onlyForMembersWhoOweYou() throws Exception {
        logIn(BOB);
        Settlement s = new Settlement();
        s.setGroupId(group.getGroupId());
        s.setCreatorId(uid(BOB));
        s.setPayerId(uid(BOB));
        s.setRecipientId(uid(ALICE));
        s.setAmountCents(1000);
        RemindersBlackBoxTest.<Void>await(cb -> settlements.createSettlement(s, cb));

        logIn(ALICE);
        try (ActivityScenario<BalanceActivity> ignored = launchBalance()) {
            waitFor(() -> viewIsDisplayed(withContentDescription("Remind Carol")));
            onView(withContentDescription("Remind Carol")).check(matches(isDisplayed()));
            onView(withContentDescription("Remind Bob")).check(doesNotExist());
        }
    }

    @Test
    public void sendReminder_recipientSeesSenderAmountGroup() throws Exception {
        logIn(ALICE);
        try (ActivityScenario<BalanceActivity> ignored = launchBalance()) {
            waitFor(() -> viewIsDisplayed(withContentDescription("Remind Carol")));
            onView(withContentDescription("Remind Carol")).perform(click());
            waitFor(() -> viewIsDisplayed(withText("Sent")));
        }

        logIn(CAROL);
        try (ActivityScenario<RemindersActivity> ignored = launchReminders()) {
            waitFor(() -> viewIsDisplayed(withText("From Alice")));
            onView(withText("From Alice")).check(matches(isDisplayed()));
            onView(withText("You owe $10.00")).check(matches(isDisplayed()));
            onView(withText("Group: Reminders test")).check(matches(isDisplayed()));
            onView(withText("Unread")).check(matches(isDisplayed()));
        }
    }

    @Test
    public void secondReminderForSameAmount_isRefused() throws Exception {
        logIn(ALICE);
        try (ActivityScenario<BalanceActivity> ignored = launchBalance()) {
            waitFor(() -> viewIsDisplayed(withContentDescription("Remind Carol")));
            onView(withContentDescription("Remind Carol")).perform(click());
            waitFor(() -> viewIsDisplayed(withText("Sent")));
        }

        try (ActivityScenario<BalanceActivity> ignored = launchBalance()) {
            waitFor(() -> viewIsDisplayed(withContentDescription("Remind Carol")));
            onView(withContentDescription("Remind Carol")).perform(click());
            Matcher<View> retryButton =
                    Matchers.allOf(
                            withContentDescription("Remind Carol"),
                            withText("Remind"),
                            isEnabled());
            waitFor(() -> viewIsDisplayed(retryButton));
            onView(withContentDescription("Remind Carol"))
                    .check(matches(Matchers.allOf(withText("Remind"), isEnabled())));
        }

        logIn(CAROL);
        try (ActivityScenario<RemindersActivity> ignored = launchReminders()) {
            waitFor(() -> viewIsDisplayed(Matchers.allOf(withId(R.id.reminderRows), hasChildCount(1))));
            onView(withText("From Alice")).check(matches(isDisplayed()));
        }
    }

    @Test
    public void markReadThenUnread_staysAfterReopening() throws Exception {
        logIn(ALICE);
        try (ActivityScenario<BalanceActivity> ignored = launchBalance()) {
            waitFor(() -> viewIsDisplayed(withContentDescription("Remind Carol")));
            onView(withContentDescription("Remind Carol")).perform(click());
            waitFor(() -> viewIsDisplayed(withText("Sent")));
        }

        logIn(CAROL);
        try (ActivityScenario<RemindersActivity> ignored = launchReminders()) {
            waitFor(() -> viewIsDisplayed(withText("Mark as read")));
            onView(withText("Mark as read")).perform(click());
            waitFor(() -> viewIsDisplayed(withText("Read")));
            onView(withText("Mark as unread")).check(matches(isDisplayed()));
        }

        try (ActivityScenario<RemindersActivity> ignored = launchReminders()) {
            waitFor(() -> viewIsDisplayed(withText("Read")));
            onView(withText("Read")).check(matches(isDisplayed()));
            onView(withText("Mark as unread")).perform(click());
            waitFor(() -> viewIsDisplayed(withText("Unread")));
            onView(withText("Mark as read")).check(matches(isDisplayed()));
        }
    }

    @Test
    public void userWithNoReminders_seesEmptyMessage() throws Exception {
        logIn(EVE);
        try (ActivityScenario<RemindersActivity> ignored = launchReminders()) {
            waitFor(() -> viewIsDisplayed(withText(startsWith("No reminders yet"))));
            onView(withText(startsWith("No reminders yet"))).check(matches(isDisplayed()));
        }
    }

    private ActivityScenario<BalanceActivity> launchBalance() {
        Intent intent = new Intent(InstrumentationRegistry.getInstrumentation().getTargetContext(), BalanceActivity.class)
                .putExtra(Extras.GROUP_ID, group.getGroupId());
        return ActivityScenario.launch(intent);
    }

    private ActivityScenario<RemindersActivity> launchReminders() {
        Intent intent = new Intent(InstrumentationRegistry.getInstrumentation().getTargetContext(), RemindersActivity.class);
        return ActivityScenario.launch(intent);
    }

    private static String uid(int i) {
        return users.get(i).getUid();
    }

    private static void logIn(int i) throws Exception {
        RemindersBlackBoxTest.<User>await(cb -> auth.login(users.get(i).getUscEmail(), PASSWORD, cb));
    }

    private static void waitFor(BooleanSupplier condition) {
        long end = SystemClock.uptimeMillis() + 10000;
        while (SystemClock.uptimeMillis() < end) {
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            if (condition.getAsBoolean()) return;
            SystemClock.sleep(100);
        }
        assertTrue("Timed out waiting for condition", condition.getAsBoolean());
    }

    private static boolean viewIsDisplayed(Matcher<View> matcher) {
        final AtomicReference<Boolean> result = new AtomicReference<>(false);
        try {
            onView(matcher).check(matches(isDisplayed()));
            result.set(true);
        } catch (Exception e) {
            // not displayed
        }
        return result.get();
    }

    private static <T> T await(Consumer<Callback<T>> action) throws Exception {
        CountDownLatch done = new CountDownLatch(1);
        AtomicReference<T> value = new AtomicReference<>();
        AtomicReference<Exception> error = new AtomicReference<>();
        action.accept(new Callback<T>() {
            @Override
            public void onSuccess(T v) {
                value.set(v);
                done.countDown();
            }

            @Override
            public void onFailure(Exception e) {
                error.set(e);
                done.countDown();
            }
        });
        assertTrue("Timed out waiting for async operation", done.await(25, TimeUnit.SECONDS));
        if (error.get() != null) {
            throw error.get();
        }
        return value.get();
    }
}
