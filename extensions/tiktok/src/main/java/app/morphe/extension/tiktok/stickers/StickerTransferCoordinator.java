package app.morphe.extension.tiktok.stickers;

import android.app.Activity;
import android.content.Context;
import android.util.Log;

import java.io.File;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Coordinates sticker discovery, conversion, publication, and WhatsApp confirmation. */
final class StickerTransferCoordinator {
    private static final String TAG = "MorpheStickers";
    private static final Object LOCK = new Object();
    private static Job currentJob;

    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "morphe-stickers");
        thread.setDaemon(true);
        return thread;
    });

    private StickerTransferCoordinator() {}

    private static final class Job {
        final Context appContext;
        final WeakReference<StickersSubpageActivity> page;
        final StickerCancellation cancellation = new StickerCancellation();

        Job(Context appContext, StickersSubpageActivity page) {
            this.appContext = appContext;
            this.page = new WeakReference<>(page);
        }
    }

    static void prepare(Activity activity) {
        if (!(activity instanceof StickersSubpageActivity)) return;
        final StickersSubpageActivity page = (StickersSubpageActivity) activity;
        Context app = page.getApplicationContext();
        if (app == null) app = page;
        final Job job = new Job(app, page);
        synchronized (LOCK) {
            if (currentJob != null && !currentJob.cancellation.isCancelled()) return;
            if (currentJob != null) currentJob.cancellation.cancel();
            currentJob = job;
        }
        final Context appContext = app;
        WORKER.execute(() -> run(appContext, job));
    }

    static void cancel(Activity activity) {
        synchronized (LOCK) {
            if (currentJob != null && currentJob.page.get() == activity) {
                currentJob.cancellation.cancel();
            }
        }
    }

    static void showCurrentPacks(StickersSubpageActivity page) {
        Context app = page.getApplicationContext();
        if (app == null) app = page;
        try {
            String uid = StickerAccount.currentUid();
            if (uid == null) {
                page.setPackSummaries(new ArrayList<>());
                return;
            }
            StickerStore.Generation generation = StickerStore.loadGenerationForAccount(app, uid);
            page.setPackSummaries(StickerStore.summaries(generation));
        } catch (Throwable error) {
            page.setPackSummaries(new ArrayList<>());
        }
    }

    private static void run(Context app, Job job) {
        StickerCancellation cancellation = job.cancellation;
        File staging = null;
        File workDir = null;
        boolean published = false;
        boolean cancelled = false;
        List<StickerStore.PackSummary> summaries = null;
        String errorMessage = null;
        try {
            cancellation.throwIfCancelled();
            String uid = StickerAccount.requireUid();
            if (!WhatsAppLauncher.isInstalled(app)) {
                throw new StickerException("WhatsApp isn't installed.");
            }
            postProgress(job, "Checking saved stickers\u2026");
            StickerRepository.LoadResult loaded = StickerRepository.load(app, cancellation,
                    message -> postProgress(job, message));
            cancellation.throwIfCancelled();
            List<StickerRepository.Favorite> favorites = loaded.favorites;
            if (favorites.isEmpty()) {
                throw new StickerException("You have no saved stickers.");
            }
            if (favorites.size() < StickerContract.MIN_STICKERS_PER_PACK) {
                throw new StickerException("You need at least 3 saved stickers to make a sticker pack.");
            }
            String currentUid = StickerAccount.requireUid();
            if (!uid.equals(currentUid)) {
                throw new StickerFatalException("TikTok account changed. Try again.");
            }
            StickerStore.Index index = StickerStore.loadOrCreateIndex(app);
            String accountScope = StickerContract.accountScope(index.salt, uid);
            int[] counts = StickerContract.splitPackCounts(favorites.size());
            if (counts == null) {
                throw new StickerException("You need at least 3 saved stickers to make a sticker pack.");
            }
            staging = StickerStore.newStagingDir(app);
            workDir = new File(app.getCacheDir(), "morphe_stickers_work_" + StickerUtil.randomHex(6));
            if (!workDir.mkdirs() && !workDir.isDirectory()) {
                throw new StickerException("Could not prepare sticker packs.");
            }
            List<StickerStore.Pack> packs = new ArrayList<>();
            int favoriteIndex = 0;
            int total = favorites.size();
            for (int packIndex = 0; packIndex < counts.length; packIndex++) {
                int count = counts[packIndex];
                List<StickerStore.StickerRow> rows = new ArrayList<>();
                String trayFile = null;
                for (int stickerIndex = 0; stickerIndex < count; stickerIndex++, favoriteIndex++) {
                    cancellation.throwIfCancelled();
                    String nowUid = StickerAccount.currentUid();
                    if (nowUid == null || !nowUid.equals(uid)) {
                        throw new StickerFatalException("TikTok account changed. Try again.");
                    }
                    postProgress(job, "Preparing sticker " + (favoriteIndex + 1) + " of " + total + "\u2026");
                    StickerRepository.Favorite favorite = favorites.get(favoriteIndex);
                    byte[] input = StickerImageLoader.fetch(app, favorite.urls,
                            favorite.stickerType, cancellation);
                    cancellation.throwIfCancelled();
                    StickerConverter.Converted converted = StickerConverter.convert(input, workDir, cancellation);
                    cancellation.throwIfCancelled();
                    String contentHash = StickerUtil.hex(StickerUtil.sha256(converted.webp), 0, 8);
                    String fileName = String.format(Locale.US, "p%02d_s%02d_%s.webp",
                            packIndex + 1, stickerIndex + 1, contentHash);
                    StickerUtil.writeFile(new File(staging, fileName), converted.webp);
                    if (stickerIndex == 0) {
                        byte[] tray = StickerConverter.makeTray(converted.webp);
                        String trayHash = StickerUtil.hex(StickerUtil.sha256(tray), 0, 8);
                        trayFile = String.format(Locale.US, "p%02d_tray_%s.png",
                                packIndex + 1, trayHash);
                        StickerUtil.writeFile(new File(staging, trayFile), tray);
                    }
                    rows.add(new StickerStore.StickerRow(fileName, favorite.emoji, favorite.title));
                }
                if (trayFile == null) throw new StickerException("Could not prepare sticker packs.");
                String packId = StickerContract.packId(index.salt, uid, packIndex);
                String packName = StickerContract.PACK_NAME_PREFIX + (packIndex + 1);
                String version = packVersion(packId, packName, trayFile, rows);
                packs.add(new StickerStore.Pack(packId, packName, version, trayFile, true, rows));
            }
            cancellation.throwIfCancelled();
            String beforePublish = StickerAccount.requireUid();
            if (!uid.equals(beforePublish)) {
                throw new StickerFatalException("TikTok account changed. Try again.");
            }
            StickerStore.Generation generation = new StickerStore.Generation(
                    StickerUtil.randomHex(16), accountScope, System.currentTimeMillis(), staging, packs);
            StickerStore.writeManifest(staging, generation);
            StickerStore.validateStaging(staging, generation);
            cancellation.throwIfCancelled();
            beforePublish = StickerAccount.requireUid();
            if (!uid.equals(beforePublish)) {
                throw new StickerFatalException("TikTok account changed. Try again.");
            }
            StickerStore.publish(app, staging, generation);
            published = true;
            summaries = StickerStore.summaries(generation);
        } catch (StickerCancelledException cancelledError) {
            cancelled = true;
        } catch (StickerException error) {
            errorMessage = error.getMessage();
            if (errorMessage == null || errorMessage.trim().isEmpty()) {
                errorMessage = "Could not prepare sticker packs.";
            }
            Log.w(TAG, "Sticker preparation failed: " + ReflectUtil.sanitizeDiagnostic(errorMessage)
                    + (error.getCause() == null ? "" : " (" + error.getCause().getClass().getSimpleName() + ")"));
        } catch (Throwable error) {
            Log.w(TAG, "Sticker preparation failed: " + error.getClass().getSimpleName());
            errorMessage = "Could not prepare sticker packs.";
        } finally {
            if (!published) StickerUtil.deleteRecursively(staging);
            StickerUtil.deleteRecursively(workDir);
            synchronized (LOCK) {
                if (currentJob == job) currentJob = null;
            }
            final String finalError = errorMessage;
            final List<StickerStore.PackSummary> finalSummaries = summaries;
            final boolean wasCancelled = cancelled;
            StickersSubpageActivity page = job.page.get();
            if (page != null) {
                page.runOnUiThread(() -> {
                    if (page.isFinishing() || page.isDestroyed()) return;
                    if (wasCancelled) {
                        page.onPreparationFinished();
                    } else if (finalError != null) {
                        page.onPreparationError(finalError);
                    } else if (finalSummaries != null) {
                        page.onPreparationSuccess(finalSummaries);
                    } else {
                        page.onPreparationFinished();
                    }
                });
            }
        }
    }

    private static void postProgress(Job job, String message) {
        final StickersSubpageActivity page = job.page.get();
        if (page == null) return;
        page.runOnUiThread(() -> {
            if (!page.isFinishing() && !page.isDestroyed()) page.onPreparationProgress(message);
        });
    }

    private static String packVersion(String packId, String packName, String trayFile,
                                      List<StickerStore.StickerRow> rows) {
        StringBuilder builder = new StringBuilder();
        builder.append(packId).append('\n').append(packName).append('\n')
                .append(trayFile).append('\n').append("animated=1\n");
        for (StickerStore.StickerRow row : rows) {
            builder.append(row.fileName).append('\n')
                    .append(row.emoji == null ? "" : row.emoji).append('\n')
                    .append(row.accessibility == null ? "" : row.accessibility).append('\n');
        }
        return StickerUtil.sha256Hex(builder.toString());
    }
}
