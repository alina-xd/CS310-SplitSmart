package com.team19.splitsmart.ui.reminder;

import android.graphics.Typeface;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;

import com.team19.splitsmart.R;
import com.team19.splitsmart.data.model.Reminder;
import com.team19.splitsmart.service.AuthService;
import com.team19.splitsmart.ui.EdgeToEdgeUtil;
import com.team19.splitsmart.util.MoneyUtil;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Payment reminders the signed-in user has received. Shows sample data for now. */
public class RemindersActivity extends AppCompatActivity {
    private String userId;
    private TextView status;
    private LinearLayout rows;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_reminders);
        EdgeToEdgeUtil.applySystemBarPadding(findViewById(R.id.main));
        userId = new AuthService().getCurrentUserId();
        status = findViewById(R.id.textRemindersStatus);
        rows = findViewById(R.id.reminderRows);
    }

    @Override
    protected void onStart() {
        super.onStart();
        status.setText(R.string.d_loading);
        status.setVisibility(View.VISIBLE);
        if (userId == null) {
            rows.removeAllViews();
            status.setText("Sign in first");
            return;
        }
        // TODO(reminders): replace sample data with ReminderService.listen
        show(sampleReminders());
    }

    private void show(List<Reminder> reminders) {
        rows.removeAllViews();
        if (reminders.isEmpty()) {
            status.setText("No reminders yet");
            status.setVisibility(View.VISIBLE);
            return;
        }
        status.setVisibility(View.GONE);
        LayoutInflater inflater = LayoutInflater.from(this);
        SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        for (Reminder reminder : reminders) {
            View row = inflater.inflate(R.layout.row_reminder, rows, false);
            boolean read = reminder.isRead();
            String sender = reminder.getSenderName();

            TextView from = row.findViewById(R.id.textReminderFrom);
            from.setText("From " + sender);
            from.setTypeface(null, read ? Typeface.NORMAL : Typeface.BOLD);
            ((TextView) row.findViewById(R.id.textReminderAmount))
                    .setText("You owe " + MoneyUtil.format(reminder.getAmountCents()));
            ((TextView) row.findViewById(R.id.textReminderGroup))
                    .setText("Group: " + reminder.getGroupName());
            ((TextView) row.findViewById(R.id.textReminderDate))
                    .setText("Sent " + dateFormat.format(new Date(reminder.getCreatedAt())));
            ((TextView) row.findViewById(R.id.textReminderState))
                    .setText(read ? "Read" : "Unread");

            Button toggle = row.findViewById(R.id.buttonToggleRead);
            toggle.setText(read ? "Mark as unread" : "Mark as read");
            toggle.setContentDescription(
                    "Mark reminder from " + sender + " as " + (read ? "unread" : "read"));
            toggle.setOnClickListener(v -> { }); // no-op until reminders are connected

            rows.addView(row);
        }
    }

    /** One unread reminder from Alice and one read reminder from Bob. */
    private static List<Reminder> sampleReminders() {
        long now = System.currentTimeMillis();
        List<Reminder> list = new ArrayList<>();
        list.add(sample("sample-1", "Alice", 1500, "Trip", now, false));
        list.add(sample("sample-2", "Bob", 333, "Dinner club", now - 3L * 24 * 60 * 60 * 1000, true));
        return list;
    }

    private static Reminder sample(
            String id, String sender, long cents, String group, long createdAt, boolean read) {
        Reminder reminder = new Reminder();
        reminder.setId(id);
        reminder.setSenderName(sender);
        reminder.setAmountCents(cents);
        reminder.setGroupName(group);
        reminder.setCreatedAt(createdAt);
        reminder.setRead(read);
        return reminder;
    }
}
