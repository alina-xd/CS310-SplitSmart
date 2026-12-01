package com.team19.splitsmart.data.repository;

import com.team19.splitsmart.data.model.Reminder;

import java.util.List;

/** Told whenever a user's reminders change, so a screen can redraw without a refresh. */
public interface ReminderListener {

    /** The user's reminders, newest first. */
    void onRemindersChanged(List<Reminder> reminders);
}
