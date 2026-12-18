package com.example;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.view.View;

import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;
import androidx.test.core.app.ApplicationProvider;

import com.example.data.db.BorrowBuddyRepository;
import com.example.data.remote.ApiClient;
import com.example.data.remote.BorrowBuddyApiRepository;
import com.example.data.remote.SessionManager;
import com.example.model.BorrowRequest;
import com.example.model.Item;
import com.example.model.User;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Critical User Journey (CUJ) and business-rule Robolectric tests for Borrow Buddy.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class BorrowBuddyCujRobolectricTest {

    private Context context;
    private BorrowBuddyRepository repo;
    private SessionManager session;
    private BorrowBuddyApiRepository apiRepo;

    @Before
    public void setUp() {
        BorrowBuddyRepository.resetForTesting();
        context = ApplicationProvider.getApplicationContext();
        session = SessionManager.getInstance(context);
        session.clearSession();
        session.setLocalSqliteMode(true);
        repo = BorrowBuddyRepository.getInstance(context);
        apiRepo = BorrowBuddyApiRepository.getInstance(context);
    }

    @After
    public void tearDown() {
        session.setLocalSqliteMode(false);
        session.clearSession();
        BorrowBuddyRepository.resetForTesting();
    }

    @Test
    public void mainActivityLaunchesAndTogglesChromeByDestination() {
        ActivityController<MainActivity> controller =
                Robolectric.buildActivity(MainActivity.class).setup();
        MainActivity activity = controller.get();
        assertNotNull(activity);

        NavHostFragment navHost = (NavHostFragment) activity.getSupportFragmentManager()
                .findFragmentById(R.id.nav_host_fragment);
        assertNotNull(navHost);
        NavController navController = navHost.getNavController();

        assertEquals(R.id.splashFragment, navController.getCurrentDestination().getId());
        assertEquals(View.GONE, activity.findViewById(R.id.app_bar_layout).getVisibility());
        assertEquals(View.GONE, activity.findViewById(R.id.bottom_navigation).getVisibility());

        navController.navigate(R.id.loginFragment);
        assertEquals(View.GONE, activity.findViewById(R.id.bottom_navigation).getVisibility());

        navController.navigate(R.id.homeFragment);
        assertEquals(View.VISIBLE, activity.findViewById(R.id.app_bar_layout).getVisibility());
        assertEquals(View.VISIBLE, activity.findViewById(R.id.bottom_navigation).getVisibility());

        navController.navigate(R.id.addItemFragment);
        assertEquals(View.VISIBLE, activity.findViewById(R.id.app_bar_layout).getVisibility());
        assertEquals(View.GONE, activity.findViewById(R.id.bottom_navigation).getVisibility());

        controller.pause().stop().destroy();
    }

    @Test
    public void unavailableItemAndRejectionBusinessRulesHold() {
        assertTrue(repo.registerUser("Owner", "owner@college.edu", "9876500001", "MCA", "pass1234"));
        Item unavailable = repo.addItem("Oscilloscope", "Needs repair", "Electronics", false);
        Item laptopStand = repo.addItem("Laptop Stand", "Aluminum foldable stand", "Electronics", true);
        assertNotNull(unavailable);
        assertNotNull(laptopStand);

        assertTrue(repo.registerUser("Student", "student@college.edu", "9876500002", "MCA", "pass1234"));

        // Unavailable item cannot receive borrow requests
        assertFalse(repo.sendBorrowRequest(unavailable.getId(), "2026-12-30"));

        // Student cannot update or delete owner's listing
        assertFalse(repo.updateItem(laptopStand.getId(), "Stolen", "Desc", "Electronics", true));
        assertFalse(repo.deleteItem(laptopStand.getId()));

        // Student sends valid borrow request, cannot approve/reject as non-owner
        assertTrue(repo.sendBorrowRequest(laptopStand.getId(), "2026-12-30"));
        List<BorrowRequest> outgoing = repo.getOutgoingRequests();
        assertEquals(1, outgoing.size());
        String reqId = outgoing.get(0).getId();
        assertFalse(repo.approveRequest(reqId));
        assertFalse(repo.rejectRequest(reqId));

        // Owner rejects request -> status REJECTED and item remains available
        assertTrue(repo.login("owner@college.edu", "pass1234"));
        assertTrue(repo.rejectRequest(reqId));
        assertTrue(repo.findItemById(laptopStand.getId()).isAvailable());
        assertEquals(BorrowRequest.STATUS_REJECTED, repo.getIncomingRequests().get(0).getStatus());
    }

    @Test
    public void apiRepositoryLocalFallbackFlowSupportsProfileItemsAndRequests() {
        AtomicReference<User> registeredOwner = new AtomicReference<>();
        apiRepo.register("Neha", "neha@college.edu", "9811122233", "CSE", "secret12",
                new ApiClient.ApiCallback<User>() {
                    @Override
                    public void onSuccess(User result) {
                        registeredOwner.set(result);
                    }

                    @Override
                    public void onError(String message) {
                    }
                });
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks();
        assertNotNull(registeredOwner.get());

        apiRepo.updateProfile("Neha Sharma", "9811122233", "MCA", new ApiClient.ApiCallback<User>() {
            @Override
            public void onSuccess(User result) {
                registeredOwner.set(result);
            }

            @Override
            public void onError(String message) {
            }
        });
        assertEquals("Neha Sharma", apiRepo.getCurrentUser().getFullName());

        AtomicReference<Item> createdItem = new AtomicReference<>();
        apiRepo.createItem("Engineering Toolkit", "Screwdrivers and pliers", "Tools", true,
                new ApiClient.ApiCallback<Item>() {
                    @Override
                    public void onSuccess(Item result) {
                        createdItem.set(result);
                    }

                    @Override
                    public void onError(String message) {
                    }
                });
        assertNotNull(createdItem.get());
        assertEquals("Engineering Toolkit", createdItem.get().getTitle());
    }
}
