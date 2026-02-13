package com.SIMATS.EduPredict;

import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.os.Bundle;
import android.util.Log;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.android.billingclient.api.AcknowledgePurchaseParams;
import com.android.billingclient.api.BillingClient;
import com.android.billingclient.api.BillingClientStateListener;
import com.android.billingclient.api.BillingFlowParams;
import com.android.billingclient.api.BillingResult;
import com.android.billingclient.api.ProductDetails;
import com.android.billingclient.api.Purchase;
import com.android.billingclient.api.PurchasesUpdatedListener;
import com.android.billingclient.api.QueryProductDetailsParams;
import com.google.android.material.button.MaterialButton;

import java.util.Collections;
import java.util.List;

public class SubscriptionActivity extends AppCompatActivity implements PurchasesUpdatedListener {

    private static final String TAG = "SubscriptionActivity";

    // This is your Subscription Product ID (SKU) - create this in Google Play Console
    // Go to: Play Console -> Your App -> Monetization -> Subscriptions
    private static final String SUBSCRIPTION_PRODUCT_ID = "edupredict_premium_subscription";

    private MaterialButton btnSubscribe, btnSkipForNow;
    private BillingClient billingClient;
    private ProductDetails productDetails;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_subscription);

        addDebugInformation();
        initializeViews();
        setupBillingClient();
        setupClickListeners();
    }

    private void addDebugInformation() {
        Log.d(TAG, "=== DEBUG INFORMATION ===");
        Log.d(TAG, "Package name: " + getPackageName());

        try {
            PackageInfo packageInfo = getPackageManager().getPackageInfo(getPackageName(), 0);
            Log.d(TAG, "Version code: " + packageInfo.getLongVersionCode());
            Log.d(TAG, "Version name: " + packageInfo.versionName);
        } catch (Exception e) {
            Log.e(TAG, "Unable to get package info", e);
        }

        Log.d(TAG, "Subscription Product ID: " + SUBSCRIPTION_PRODUCT_ID);
        Log.d(TAG, "=========================");
    }

    private void initializeViews() {
        btnSubscribe = findViewById(R.id.btnSubscribe);
        btnSkipForNow = findViewById(R.id.btnSkipForNow);
    }

    private void setupBillingClient() {
        billingClient = BillingClient.newBuilder(this)
                .setListener(this)
                .enablePendingPurchases()
                .build();

        billingClient.startConnection(new BillingClientStateListener() {
            @Override
            public void onBillingSetupFinished(@NonNull BillingResult billingResult) {
                if (billingResult.getResponseCode() == BillingClient.BillingResponseCode.OK) {
                    Log.d(TAG, "Billing client setup successful");
                    querySubscriptionDetails();
                    // Check if user already has an active subscription
                    checkExistingSubscription();
                } else {
                    Log.e(TAG, "Billing setup failed: " + billingResult.getDebugMessage());
                    runOnUiThread(() -> {
                        Toast.makeText(SubscriptionActivity.this, 
                            "Billing service unavailable", Toast.LENGTH_SHORT).show();
                    });
                }
            }

            @Override
            public void onBillingServiceDisconnected() {
                Log.d(TAG, "Billing service disconnected");
                // Retry connection
                retryBillingConnection();
            }
        });
    }

    private void retryBillingConnection() {
        // Simple retry mechanism
        if (billingClient != null && !billingClient.isReady()) {
            billingClient.startConnection(new BillingClientStateListener() {
                @Override
                public void onBillingSetupFinished(@NonNull BillingResult billingResult) {
                    if (billingResult.getResponseCode() == BillingClient.BillingResponseCode.OK) {
                        Log.d(TAG, "Billing client reconnected successfully");
                        querySubscriptionDetails();
                    }
                }

                @Override
                public void onBillingServiceDisconnected() {
                    Log.d(TAG, "Billing service still disconnected");
                }
            });
        }
    }

    private void checkExistingSubscription() {
        billingClient.queryPurchasesAsync(
            BillingClient.ProductType.SUBS,
            (billingResult, purchases) -> {
                if (billingResult.getResponseCode() == BillingClient.BillingResponseCode.OK) {
                    for (Purchase purchase : purchases) {
                        if (purchase.getPurchaseState() == Purchase.PurchaseState.PURCHASED) {
                            // User has an active subscription
                            Log.d(TAG, "User has active subscription");
                            savePremiumStatus(true);
                            runOnUiThread(() -> {
                                Toast.makeText(this, "You already have Premium access!", 
                                    Toast.LENGTH_SHORT).show();
                                navigateToLogin();
                            });
                            return;
                        }
                    }
                }
            }
        );
    }

    private void querySubscriptionDetails() {
        QueryProductDetailsParams.Product product =
                QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(SUBSCRIPTION_PRODUCT_ID)
                        .setProductType(BillingClient.ProductType.SUBS)
                        .build();

        QueryProductDetailsParams params =
                QueryProductDetailsParams.newBuilder()
                        .setProductList(Collections.singletonList(product))
                        .build();

        billingClient.queryProductDetailsAsync(params, (billingResult, productDetailsList) -> {
            if (billingResult.getResponseCode() == BillingClient.BillingResponseCode.OK &&
                    !productDetailsList.isEmpty()) {

                productDetails = productDetailsList.get(0);
                Log.d(TAG, "Subscription product loaded successfully");
                Log.d(TAG, "Product: " + productDetails.getName() + 
                          " - " + productDetails.getDescription());

            } else {
                Log.e(TAG, "Subscription product not found in Play Console");
                Log.e(TAG, "Response code: " + billingResult.getResponseCode());
                Log.e(TAG, "Debug message: " + billingResult.getDebugMessage());
                Log.e(TAG, "Make sure to create the subscription in Play Console with ID: " 
                         + SUBSCRIPTION_PRODUCT_ID);
            }
        });
    }

    private void setupClickListeners() {
        btnSkipForNow.setOnClickListener(v -> navigateToLogin());
        btnSubscribe.setOnClickListener(v -> launchSubscriptionFlow());
    }

    private void launchSubscriptionFlow() {
        if (!billingClient.isReady()) {
            Toast.makeText(this, "Billing service not ready. Please try again.", 
                Toast.LENGTH_SHORT).show();
            setupBillingClient(); // Try to reconnect
            return;
        }

        if (productDetails == null || productDetails.getSubscriptionOfferDetails() == null) {
            Toast.makeText(this, 
                "Subscription not available yet. Please check Play Console setup.", 
                Toast.LENGTH_LONG).show();
            Log.e(TAG, "Product details not available. Ensure subscription is created in Play Console.");
            return;
        }

        // Get the first offer (base plan)
        ProductDetails.SubscriptionOfferDetails offerDetails =
                productDetails.getSubscriptionOfferDetails().get(0);

        BillingFlowParams.ProductDetailsParams productDetailsParams =
                BillingFlowParams.ProductDetailsParams.newBuilder()
                        .setProductDetails(productDetails)
                        .setOfferToken(offerDetails.getOfferToken())
                        .build();

        BillingFlowParams billingFlowParams =
                BillingFlowParams.newBuilder()
                        .setProductDetailsParamsList(Collections.singletonList(productDetailsParams))
                        .build();

        BillingResult result = billingClient.launchBillingFlow(this, billingFlowParams);
        
        if (result.getResponseCode() != BillingClient.BillingResponseCode.OK) {
            Log.e(TAG, "Failed to launch billing flow: " + result.getDebugMessage());
            Toast.makeText(this, "Failed to start purchase. Please try again.", 
                Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onPurchasesUpdated(@NonNull BillingResult billingResult, List<Purchase> purchases) {
        switch (billingResult.getResponseCode()) {
            case BillingClient.BillingResponseCode.OK:
                if (purchases != null) {
                    for (Purchase purchase : purchases) {
                        handlePurchase(purchase);
                    }
                }
                break;

            case BillingClient.BillingResponseCode.USER_CANCELED:
                Log.d(TAG, "User canceled the purchase");
                Toast.makeText(this, "Purchase canceled", Toast.LENGTH_SHORT).show();
                break;

            case BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED:
                Log.d(TAG, "User already owns this subscription");
                Toast.makeText(this, "You already have an active subscription!", 
                    Toast.LENGTH_SHORT).show();
                savePremiumStatus(true);
                navigateToLogin();
                break;

            case BillingClient.BillingResponseCode.SERVICE_UNAVAILABLE:
                Toast.makeText(this, "Billing service unavailable. Please try again later.", 
                    Toast.LENGTH_SHORT).show();
                break;

            case BillingClient.BillingResponseCode.BILLING_UNAVAILABLE:
                Toast.makeText(this, "Billing not available. Check your Google Play setup.", 
                    Toast.LENGTH_SHORT).show();
                break;

            case BillingClient.BillingResponseCode.ITEM_UNAVAILABLE:
                Toast.makeText(this, "Subscription not available in your region.", 
                    Toast.LENGTH_SHORT).show();
                break;

            default:
                Log.e(TAG, "Purchase failed with code: " + billingResult.getResponseCode());
                Log.e(TAG, "Debug message: " + billingResult.getDebugMessage());
                Toast.makeText(this,
                        "Purchase failed: " + billingResult.getDebugMessage(),
                        Toast.LENGTH_LONG).show();
        }
    }

    private void handlePurchase(Purchase purchase) {
        if (purchase.getPurchaseState() == Purchase.PurchaseState.PURCHASED) {
            // Acknowledge the purchase if not already acknowledged
            if (!purchase.isAcknowledged()) {
                AcknowledgePurchaseParams acknowledgeParams =
                        AcknowledgePurchaseParams.newBuilder()
                                .setPurchaseToken(purchase.getPurchaseToken())
                                .build();

                billingClient.acknowledgePurchase(acknowledgeParams, billingResult -> {
                    if (billingResult.getResponseCode() == BillingClient.BillingResponseCode.OK) {
                        Log.d(TAG, "Purchase acknowledged successfully");
                        onSubscriptionSuccess();
                    } else {
                        Log.e(TAG, "Failed to acknowledge purchase: " + billingResult.getDebugMessage());
                        // Still grant access as purchase was successful
                        onSubscriptionSuccess();
                    }
                });
            } else {
                Log.d(TAG, "Purchase already acknowledged");
                onSubscriptionSuccess();
            }
        } else if (purchase.getPurchaseState() == Purchase.PurchaseState.PENDING) {
            // Payment is pending (e.g., cash payment or slow card)
            Toast.makeText(this, 
                "Purchase pending. You'll get Premium access once payment completes.", 
                Toast.LENGTH_LONG).show();
        }
    }

    private void onSubscriptionSuccess() {
        runOnUiThread(() -> {
            Toast.makeText(this,
                    "🎉 Subscription successful! Welcome to Premium.",
                    Toast.LENGTH_LONG).show();
        });

        savePremiumStatus(true);
        navigateToLogin();
    }

    private void savePremiumStatus(boolean isPremium) {
        SharedPreferences prefs = getSharedPreferences("subscription_prefs", MODE_PRIVATE);
        prefs.edit()
                .putBoolean("is_premium_user", isPremium)
                .putLong("subscription_time", System.currentTimeMillis())
                .apply();
        
        Log.d(TAG, "Premium status saved: " + isPremium);
    }

    private void navigateToLogin() {
        Intent intent = new Intent(this, LoginPage.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    @Override
    public void onBackPressed() {
        // Prevent going back to splash screen
        navigateToLogin();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (billingClient != null) {
            billingClient.endConnection();
        }
    }
}
