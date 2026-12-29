package app.morphe.extension.tiktok.stickers;

import android.app.Activity;

/** Coordinates sticker discovery, conversion, publication, and WhatsApp confirmation. */
final class StickerTransferCoordinator {
    private StickerTransferCoordinator() {}

    static void prepare(Activity activity) {
        if (!(activity instanceof StickersSubpageActivity)) return;
        ((StickersSubpageActivity) activity).onPreparationError(
                "Could not load saved stickers.");
        // Kept minimal while the data pipeline is implemented next.
    }

    static void cancel(Activity activity) {
        // Worker cancellation is wired once the repository pipeline is added.
    }
}
