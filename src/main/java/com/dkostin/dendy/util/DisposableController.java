package com.dkostin.dendy.util;

/**
 * Implemented by FXML controllers that own active timers or resources requiring
 * deterministic cleanup when navigating away or closing the window.
 */
public interface DisposableController {

    void dispose();
}
