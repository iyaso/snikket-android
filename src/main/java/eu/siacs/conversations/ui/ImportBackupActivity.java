package eu.siacs.conversations.ui;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;
import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.compose.ui.platform.ComposeView;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Transformations;
import androidx.work.OneTimeWorkRequest;
import androidx.work.OutOfQuotaPolicy;
import androidx.work.WorkInfo;
import androidx.work.WorkManager;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableSet;
import com.google.common.collect.Iterables;
import com.google.common.util.concurrent.FutureCallback;
import com.google.common.util.concurrent.Futures;
import eu.siacs.conversations.Config;
import eu.siacs.conversations.R;
import eu.siacs.conversations.data.AppPreferencesStore;
import eu.siacs.conversations.ui.compose.backup.BackupFileUiItem;
import eu.siacs.conversations.ui.compose.backup.ImportBackupActions;
import eu.siacs.conversations.ui.compose.backup.ImportBackupHost;
import eu.siacs.conversations.ui.compose.backup.ImportBackupUiState;
import eu.siacs.conversations.utils.BackupFile;
import eu.siacs.conversations.utils.BackupFileHeader;
import eu.siacs.conversations.worker.ImportBackupWorker;
import java.io.IOException;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import kotlinx.coroutines.flow.MutableStateFlow;
import kotlinx.coroutines.flow.StateFlowKt;

public class ImportBackupActivity extends ActionBarActivity {

    private final MutableStateFlow<ImportBackupUiState> uiState =
            StateFlowKt.MutableStateFlow(new ImportBackupUiState());

    private final Map<Uri, BackupFile> backupFileByUri = new HashMap<>();
    private LiveData<Boolean> inProgressImport;
    private Uri currentRestoreDialog;
    private UUID currentWorkRequest;
    private boolean finishOnDialogCancel = false;

    private final ActivityResultLauncher<String[]> requestPermissions =
            registerForActivityResult(
                    new ActivityResultContracts.RequestMultiplePermissions(),
                    results -> {
                        if (results.containsValue(Boolean.TRUE)) {
                            loadBackupFiles();
                        }
                    });

    private final ActivityResultLauncher<String> openBackup =
            registerForActivityResult(
                    new ActivityResultContracts.GetContent(),
                    uri -> {
                        if (uri != null) {
                            openBackupFileFromUri(uri, false);
                        }
                    });

    @Override
    protected void onCreate(final Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        AppPreferencesStore.INSTANCE.init(this);

        final ComposeView composeView = new ComposeView(this);
        setContentView(composeView);
        ImportBackupHost.attach(
                composeView,
                uiState,
                new ImportBackupActions() {
                    @Override
                    public void onBack() {
                        finish();
                    }

                    @Override
                    public void onPickBackupFile() {
                        openBackup.launch("*/*");
                    }

                    @Override
                    public void onSelectBackup(@NonNull BackupFileUiItem item) {
                        finishOnDialogCancel = false;
                        currentRestoreDialog = item.getUri();
                        updateState(
                                uiState.getValue().getFiles(),
                                uiState.getValue().isRestoring(),
                                item,
                                uiState.getValue().getSnackbarMessage());
                    }

                    @Override
                    public void onDismissPasswordDialog() {
                        currentRestoreDialog = null;
                        updateState(
                                uiState.getValue().getFiles(),
                                uiState.getValue().isRestoring(),
                                null,
                                uiState.getValue().getSnackbarMessage());
                        if (finishOnDialogCancel) {
                            finish();
                        }
                    }

                    @Override
                    public void onConfirmRestore(
                            @NonNull BackupFileUiItem item, @NonNull String password) {
                        currentRestoreDialog = null;
                        updateState(
                                uiState.getValue().getFiles(),
                                uiState.getValue().isRestoring(),
                                null,
                                null);
                        final BackupFile backupFile = backupFileByUri.get(item.getUri());
                        if (backupFile != null) {
                            importBackup(backupFile, password, true);
                        } else {
                            showSnackbar(getString(R.string.unable_to_restore_backup));
                        }
                    }

                    @Override
                    public void onSnackbarConsumed() {
                        updateState(
                                uiState.getValue().getFiles(),
                                uiState.getValue().isRestoring(),
                                uiState.getValue().getSelectedForPassword(),
                                null);
                    }
                });

        final var workManager = WorkManager.getInstance(this);
        final var imports =
                workManager.getWorkInfosByTagLiveData(ImportBackupWorker.TAG_IMPORT_BACKUP);
        this.inProgressImport =
                Transformations.map(
                        imports, infos -> Iterables.any(infos, i -> !i.getState().isFinished()));

        this.inProgressImport.observe(
                this,
                inProgress ->
                        updateState(
                                uiState.getValue().getFiles(),
                                Boolean.TRUE.equals(inProgress),
                                uiState.getValue().getSelectedForPassword(),
                                uiState.getValue().getSnackbarMessage()));

        if (savedInstanceState != null) {
            final var savedWork = savedInstanceState.getString("current-work-request");
            if (savedWork != null) {
                this.currentWorkRequest = UUID.fromString(savedWork);
            }
            final var savedDialog = savedInstanceState.getString("current-restore-dialog");
            if (savedDialog != null) {
                this.currentRestoreDialog = Uri.parse(savedDialog);
            }
        }
        monitorWorkRequest(this.currentWorkRequest);
        if (this.currentRestoreDialog != null) {
            openBackupFileFromUri(this.currentRestoreDialog, false);
        }
    }

    private void updateState(
            final List<BackupFileUiItem> files,
            final boolean restoring,
            final BackupFileUiItem selected,
            final String snackbar) {
        uiState.setValue(new ImportBackupUiState(files, restoring, selected, snackbar));
    }

    private void showSnackbar(final String message) {
        final var cur = uiState.getValue();
        updateState(cur.getFiles(), cur.isRestoring(), cur.getSelectedForPassword(), message);
    }

    @Override
    public void onSaveInstanceState(@NonNull final Bundle bundle) {
        if (this.currentWorkRequest != null) {
            bundle.putString("current-work-request", this.currentWorkRequest.toString());
        }
        if (this.currentRestoreDialog != null) {
            bundle.putString("current-restore-dialog", this.currentRestoreDialog.toString());
        }
        super.onSaveInstanceState(bundle);
    }

    @Override
    public void onStart() {
        super.onStart();

        final var intent = getIntent();
        final var action = intent == null ? null : intent.getAction();
        final var data = intent == null ? null : intent.getData();
        if (Intent.ACTION_VIEW.equals(action) && data != null) {
            openBackupFileFromUri(data, true);
            setIntent(new Intent(Intent.ACTION_MAIN));
            return;
        }

        final List<String> desiredPermission;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            desiredPermission =
                    ImmutableList.of(
                            Manifest.permission.READ_MEDIA_IMAGES,
                            Manifest.permission.READ_MEDIA_VIDEO,
                            Manifest.permission.READ_MEDIA_AUDIO,
                            Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED);
        } else if (Build.VERSION.SDK_INT == Build.VERSION_CODES.TIRAMISU) {
            desiredPermission =
                    ImmutableList.of(
                            Manifest.permission.READ_MEDIA_IMAGES,
                            Manifest.permission.READ_MEDIA_VIDEO,
                            Manifest.permission.READ_MEDIA_AUDIO);
        } else {
            desiredPermission = ImmutableList.of(Manifest.permission.READ_EXTERNAL_STORAGE);
        }
        final Set<String> declaredPermission = getDeclaredPermission();
        if (declaredPermission.containsAll(desiredPermission)) {
            requestPermissions.launch(desiredPermission.toArray(new String[0]));
        } else {
            loadBackupFiles();
        }
    }

    private Set<String> getDeclaredPermission() {
        final String[] permissions;
        try {
            permissions =
                    getPackageManager()
                            .getPackageInfo(getPackageName(), PackageManager.GET_PERMISSIONS)
                            .requestedPermissions;
        } catch (final PackageManager.NameNotFoundException e) {
            return Collections.emptySet();
        }
        if (permissions == null) {
            return Collections.emptySet();
        }
        return ImmutableSet.copyOf(permissions);
    }

    private BackupFileUiItem toUiItem(final BackupFile bf) {
        backupFileByUri.put(bf.getUri(), bf);
        final String accountLabel = bf.getHeader().getJid().asBareJid().toString();
        final String formatted =
                DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                        .format(new Date(bf.getHeader().getTimestamp()));
        return new BackupFileUiItem(bf.getUri(), accountLabel, bf.getHeader().getApp(), formatted);
    }

    private void loadBackupFiles() {
        final var future = BackupFile.listAsync(getApplicationContext());
        Futures.addCallback(
                future,
                new FutureCallback<>() {
                    @Override
                    public void onSuccess(List<BackupFile> files) {
                        final List<BackupFileUiItem> items = new ArrayList<>();
                        if (files != null) {
                            for (final BackupFile bf : files) {
                                items.add(toUiItem(bf));
                            }
                        }
                        final var cur = uiState.getValue();
                        updateState(
                                items,
                                cur.isRestoring(),
                                cur.getSelectedForPassword(),
                                cur.getSnackbarMessage());
                    }

                    @Override
                    public void onFailure(@NonNull Throwable t) {}
                },
                ContextCompat.getMainExecutor(getApplication()));
    }

    private void openBackupFileFromUri(final Uri uri, final boolean finishOnCancel) {
        final var backupFileFuture = BackupFile.readAsync(this, uri);
        Futures.addCallback(
                backupFileFuture,
                new FutureCallback<>() {
                    @Override
                    public void onSuccess(final BackupFile backupFile) {
                        final BackupFileUiItem item = toUiItem(backupFile);
                        finishOnDialogCancel = finishOnCancel;
                        currentRestoreDialog = backupFile.getUri();
                        final var cur = uiState.getValue();
                        updateState(
                                cur.getFiles(),
                                cur.isRestoring(),
                                item,
                                cur.getSnackbarMessage());
                    }

                    @Override
                    public void onFailure(@NonNull final Throwable throwable) {
                        Log.d(Config.LOGTAG, "could not open backup file " + uri, throwable);
                        showBackupThrowable(throwable);
                    }
                },
                ContextCompat.getMainExecutor(getApplication()));
    }

    private void showBackupThrowable(final Throwable throwable) {
        if (throwable instanceof BackupFileHeader.OutdatedBackupFileVersion) {
            showSnackbar(getString(R.string.outdated_backup_file_format));
        } else if (throwable instanceof IOException
                || throwable instanceof IllegalArgumentException) {
            showSnackbar(getString(R.string.not_a_backup_file));
        } else if (throwable instanceof SecurityException e) {
            Log.d(Config.LOGTAG, "not able to parse backup file", e);
            showSnackbar(getString(R.string.sharing_application_not_grant_permission));
        } else {
            showSnackbar(getString(R.string.unable_to_restore_backup));
        }
    }

    private void importBackup(
            final BackupFile backupFile, final String password, final boolean includeOmemo) {
        final OneTimeWorkRequest importBackupWorkRequest =
                new OneTimeWorkRequest.Builder(ImportBackupWorker.class)
                        .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                        .setInputData(
                                ImportBackupWorker.data(
                                        password, backupFile.getUri(), includeOmemo))
                        .addTag(ImportBackupWorker.TAG_IMPORT_BACKUP)
                        .build();

        final var id = importBackupWorkRequest.getId();
        this.currentWorkRequest = id;
        monitorWorkRequest(id);

        final var workManager = WorkManager.getInstance(this);
        workManager.enqueue(importBackupWorkRequest);
    }

    private void monitorWorkRequest(final UUID uuid) {
        if (uuid == null) {
            return;
        }
        Log.d(Config.LOGTAG, "monitorWorkRequest(" + uuid + ")");
        final var workInfoLiveData = WorkManager.getInstance(this).getWorkInfoByIdLiveData(uuid);
        workInfoLiveData.observe(
                this,
                workInfo -> {
                    if (workInfo == null) return;
                    final var state = workInfo.getState();
                    if (state.isFinished()) {
                        this.currentWorkRequest = null;
                    }
                    if (state == WorkInfo.State.FAILED) {
                        final var data = workInfo.getOutputData();
                        final var reason =
                                ImportBackupWorker.Reason.valueOfOrGeneric(
                                        data.getString("reason"));
                        switch (reason) {
                            case DECRYPTION_FAILED ->
                                    showSnackbar(getString(R.string.unable_to_decrypt_backup));
                            case ACCOUNT_ALREADY_EXISTS ->
                                    showSnackbar(getString(R.string.account_already_setup));
                            default -> showSnackbar(getString(R.string.unable_to_restore_backup));
                        }
                    } else if (state == WorkInfo.State.SUCCEEDED) {
                        onBackupRestored();
                    }
                });
    }

    private void onBackupRestored() {
        final var intent = new Intent(this, ConversationActivity.class);
        intent.addFlags(
                Intent.FLAG_ACTIVITY_CLEAR_TOP
                        | Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
