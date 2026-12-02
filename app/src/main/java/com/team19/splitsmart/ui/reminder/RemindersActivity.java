package com.team19.splitsmart.ui.reminder;

import android.graphics.Typeface;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.color.MaterialColors;
import com.google.firebase.firestore.ListenerRegistration;
import com.team19.splitsmart.R;
import com.team19.splitsmart.data.model.Reminder;
import com.team19.splitsmart.service.AuthService;
import com.team19.splitsmart.service.ReminderService;
import com.team19.splitsmart.ui.EdgeToEdgeUtil;
import com.team19.splitsmart.util.Callback;
import com.team19.splitsmart.util.MoneyUtil;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Payment reminders the signed-in user has received, kept up to date while the screen is open. */
public class RemindersActivity extends AppCompatActivity {
    private final ReminderService reminderService = new ReminderService();
    private ListenerRegistration registration;
    private int generation;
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
        final int request = ++generation;
        registration =
                reminderService.listen(
                        userId,
                        reminders -> {
                            if (request == generation) show(reminders);
                        });
    }

    @Override
    protected void onStop() {
        generation++;
        if (registration != null) {
            registration.remove();
            registration = null;
        }
        super.onStop();
    }

    private void show(List<Reminder> reminders) {
        rows.removeAllViews();
        if (reminders.isEmpty()) {
            status.setText(
                    "No reminders yet. When a group member reminds you about a payment, it shows up here.");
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
            TextView state = row.findViewById(R.id.textReminderState);
            state.setText(read ? "Read" : "Unread");
            state.setTextColor(
                    MaterialColors.getColor(
                            state,
                            read
                                    ? android.R.attr.textColorSecondary
                                    : androidx.appcompat.R.attr.colorPrimary));

            Button toggle = row.findViewById(R.id.buttonToggleRead);
            toggle.setText(read ? "Mark as unread" : "Mark as read");
            toggle.setContentDescription(
                    "Mark reminder from " + sender + " as " + (read ? "unread" : "read"));
            toggle.setOnClickListener(
                    v -> {
                        toggle.setEnabled(false);
                        reminderService.setRead(
                                reminder.getId(),
                                userId,
                                !read,
                                new Callback<Void>() {
                                    @Override
                                    public void onSuccess(Void unused) {
                                        // The listener redraws the list with the new state.
                                    }

                                    @Override
                                    public void onFailure(Exception e) {
                                        toggle.setEnabled(true);
                                        Toast.makeText(
                                                        RemindersActivity.this,
                                                        e.getMessage(),
                                                        Toast.LENGTH_LONG)
                                                .show();
                                    }
                                });
                    });

            rows.addView(row);
        }
    }
}
