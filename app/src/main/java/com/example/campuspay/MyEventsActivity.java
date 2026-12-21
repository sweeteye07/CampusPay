package com.example.campuspay;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class MyEventsActivity extends AppCompatActivity {

    private FirebaseFirestore db;
    private FirebaseAuth mAuth;

    private RecyclerView recyclerView;
    private TextView tvEmpty;

    private MyEventAdapter adapter;

    private final List<MyEvent> items = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_my_events);

        db = FirebaseFirestore.getInstance();
        mAuth = FirebaseAuth.getInstance();

        com.google.android.material.appbar.MaterialToolbar toolbar =
                findViewById(R.id.toolbarMyEvents);

        toolbar.setNavigationOnClickListener(v -> finish());

        recyclerView = findViewById(R.id.myEventsRecyclerView);
        tvEmpty = findViewById(R.id.tvMyEventsEmpty);

        recyclerView.setLayoutManager(new LinearLayoutManager(this));

        adapter = new MyEventAdapter(items);
        recyclerView.setAdapter(adapter);

        resolveRoleThenLoad();
    }

    /** My Events is students-only. */
    private void resolveRoleThenLoad() {
        if (mAuth.getCurrentUser() == null) {
            Toast.makeText(this, "Please log in again",
                    Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        db.collection("users")
                .document(mAuth.getCurrentUser().getUid())
                .get()
                .addOnSuccessListener(userDoc -> {
                    if (!UserRole.isStudent(userDoc.getString("role"))) {
                        Toast.makeText(this, "My Events is for students",
                                Toast.LENGTH_LONG).show();
                        finish();
                        return;
                    }
                    loadMyEvents();
                })
                .addOnFailureListener(e -> loadMyEvents());
    }

    private void loadMyEvents() {

        if (mAuth.getCurrentUser() == null) {
            Toast.makeText(this, "Please log in again",
                    Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        String userId = mAuth.getCurrentUser().getUid();

        db.collection("registrations")
                .whereEqualTo("userId", userId)
                .get()
                .addOnSuccessListener(registrationSnapshot -> {

                    if (registrationSnapshot.isEmpty()) {
                        showEmpty();
                        return;
                    }

                    loadAttendanceAndBuildList(
                            userId,
                            registrationSnapshot.getDocuments()
                    );
                })
                .addOnFailureListener(e ->
                        Toast.makeText(
                                this,
                                "Failed to load events: "
                                        + e.getMessage(),
                                Toast.LENGTH_LONG
                        ).show()
                );
    }

    private void loadAttendanceAndBuildList(
            String userId,
            List<DocumentSnapshot> registrations
    ) {

        db.collection("attendance")
                .whereEqualTo("userId", userId)
                .get()
                .addOnSuccessListener(attendanceSnapshot -> {

                    Set<String> attendedEventIds = new HashSet<>();

                    attendanceSnapshot.getDocuments().forEach(document -> {

                        String eventId = document.getString("eventId");

                        if (eventId != null) {
                            attendedEventIds.add(eventId);
                        }
                    });

                    buildList(registrations, attendedEventIds);
                })
                .addOnFailureListener(e -> {

                    buildList(registrations, new HashSet<>());

                    Toast.makeText(
                            this,
                            "Could not load attendance status",
                            Toast.LENGTH_SHORT
                    ).show();
                });
    }

    private void buildList(
            List<DocumentSnapshot> registrations,
            Set<String> attendedEventIds
    ) {

        items.clear();

        Set<String> seenEventIds = new HashSet<>();

        registrations.forEach(document -> {

            String eventId = document.getString("eventId");

            if (eventId == null || !seenEventIds.add(eventId)) {
                return;
            }

            String title = document.getString("eventTitle");

            if (title == null) {
                title = "Campus Event";
            }

            // Registration docs only carry userId/eventId/eventTitle/
            // registeredAt; date and credits always come from the event
            // document in enrichMissingDetails().
            items.add(
                    new MyEvent(
                            eventId,
                            title,
                            null,
                            0L,
                            attendedEventIds.contains(eventId)
                    )
            );
        });

        if (items.isEmpty()) {
            showEmpty();
            return;
        }

        tvEmpty.setVisibility(View.GONE);
        recyclerView.setVisibility(View.VISIBLE);

        adapter.notifyDataSetChanged();

        enrichMissingDetails();
    }

    /**
     * Fills date/credits from the event document. Position is looked up
     * by event id when the response arrives, so concurrent updates cannot
     * shift an item onto the wrong row.
     */
    private void enrichMissingDetails() {

        for (MyEvent item : new ArrayList<>(items)) {

            if (item.getCredits() != 0L && item.getDate() != null) {
                continue;
            }

            final MyEvent current = item;

            db.collection("events")
                    .document(current.getEventId())
                    .get()
                    .addOnSuccessListener(document -> {

                        int position = indexOfEvent(current.getEventId());

                        if (!document.exists() || position < 0) {
                            return;
                        }

                        Long credits = document.getLong("credits");
                        String date = document.getString("date");
                        String title = document.getString("title");

                        items.set(
                                position,
                                new MyEvent(
                                        current.getEventId(),
                                        title != null ? title : current.getTitle(),
                                        date,
                                        credits != null ? credits : 0L,
                                        current.isAttended()
                                )
                        );

                        adapter.notifyItemChanged(position);
                    });
        }
    }

    private int indexOfEvent(String eventId) {
        for (int index = 0; index < items.size(); index++) {
            if (eventId.equals(items.get(index).getEventId())) {
                return index;
            }
        }
        return -1;
    }

    private void showEmpty() {
        items.clear();
        adapter.notifyDataSetChanged();

        recyclerView.setVisibility(View.GONE);
        tvEmpty.setVisibility(View.VISIBLE);
    }
}