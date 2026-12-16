package dev.starkbit.saki.voiceinput;

import android.os.Bundle;
import dev.starkbit.saki.endpoint.EndpointSender;
import dev.starkbit.saki.prefs.Prefs;

public final class EndpointRequest {
    public static final String EXTRA_SEND_TO_ENDPOINT = "dev.starkbit.saki.extra.SEND_TO_ENDPOINT";
    public static final String RESULT_SENT = "dev.starkbit.saki.result.SENT";
    public static final String RESULT_MESSAGE = "dev.starkbit.saki.result.MESSAGE";

    private EndpointRequest() {}

    static EndpointSender.Endpoint target(Prefs prefs) {
        boolean[] configured = new boolean[EndpointSender.COUNT];
        for (int i = 1; i <= EndpointSender.COUNT; i++)
            configured[i - 1] = EndpointSender.load(prefs, i).isConfigured();
        int picked = EndpointSender.pickQuickRecord(prefs.quickRecordEndpoint(), configured);
        return picked == 0 ? null : EndpointSender.load(prefs, picked);
    }

    static Bundle outcome(boolean sent, String message) {
        Bundle bundle = new Bundle();
        bundle.putBoolean(RESULT_SENT, sent);
        bundle.putString(RESULT_MESSAGE, message);
        return bundle;
    }
}
