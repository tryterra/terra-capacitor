package co.tryterra.capacitor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import co.tryterra.terra.TerraError;
import co.tryterra.terra.enums.Connections;
import co.tryterra.terra.enums.CustomPermissions;
import com.getcapacitor.JSObject;
import com.getcapacitor.PluginCall;
import java.util.Arrays;
import java.util.HashSet;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

public class TerraPluginTest {

    /** Captures the resolved payload instead of sending it over the bridge. */
    private static final class RecordingCall extends PluginCall {

        JSObject resolved;

        RecordingCall(String methodName, JSObject data) {
            super(null, "TerraCapacitor", "callback", methodName, data);
        }

        @Override
        public void resolve(JSObject data) {
            resolved = data;
        }
    }

    private static JSObject healthConnectOptions() {
        JSObject options = new JSObject();
        options.put("connection", "HEALTH_CONNECT");
        options.put("token", "token");
        options.put("schedulerOn", true);
        options.put("startIntent", JSONObject.NULL);
        return options;
    }

    private static void assertNotInitialised(RecordingCall call) {
        assertNotNull(call.resolved);
        assertFalse(call.resolved.getBool("success"));
        assertEquals(TerraPlugin.NOT_INITIALISED_MESSAGE, call.resolved.getString("error"));
    }

    @Test
    public void parseConnectionMapsAndroidConnections() {
        assertEquals(Connections.HEALTH_CONNECT, TerraPlugin.parseConnection("HEALTH_CONNECT"));
        assertEquals(Connections.SAMSUNG, TerraPlugin.parseConnection("SAMSUNG"));
        assertEquals(Connections.FREESTYLE_LIBRE, TerraPlugin.parseConnection("FREESTYLE_LIBRE"));
    }

    @Test
    public void parseConnectionKeepsDeprecatedGoogleFit() {
        assertEquals(Connections.GOOGLE_FIT, TerraPlugin.parseConnection("GOOGLE"));
    }

    @Test
    public void parseConnectionRejectsUnsupportedNames() {
        assertNull(TerraPlugin.parseConnection("APPLE_HEALTH"));
        assertNull(TerraPlugin.parseConnection("NOT_A_CONNECTION"));
        assertNull(TerraPlugin.parseConnection(null));
    }

    @Test
    public void parseCustomPermissionsMapsKnownNamesAndSkipsUnknown() {
        JSONArray names = new JSONArray(Arrays.asList("STEPS", "WORKOUT_TYPES", "NOT_A_PERMISSION"));

        assertEquals(
            new HashSet<>(Arrays.asList(CustomPermissions.STEPS, CustomPermissions.WORKOUT_TYPE)),
            TerraPlugin.parseCustomPermissions(names)
        );
    }

    @Test
    public void parseCustomPermissionsTreatsMissingAsEmpty() {
        assertTrue(TerraPlugin.parseCustomPermissions(null).isEmpty());
        assertTrue(TerraPlugin.parseCustomPermissions(JSONObject.NULL).isEmpty());
    }

    @Test
    public void parseCustomPermissionsRejectsNonLists() {
        assertNull(TerraPlugin.parseCustomPermissions(new JSObject().put("STEPS", true)));
        assertNull(TerraPlugin.parseCustomPermissions("STEPS"));
        assertNull(TerraPlugin.parseCustomPermissions(new JSONArray().put("STEPS").put(1)));
    }

    @Test
    public void initConnectionRejectsNonListCustomPermissions() {
        JSObject options = healthConnectOptions();
        options.put("customPermissions", new JSObject().put("STEPS", true));
        RecordingCall call = new RecordingCall("initConnection", options);

        new TerraPlugin().initConnection(call);

        assertFalse(call.resolved.getBool("success"));
        assertEquals(TerraPlugin.INVALID_CUSTOM_PERMISSIONS_MESSAGE, call.resolved.getString("error"));
    }

    @Test
    public void initConnectionBeforeInitTerraFails() {
        JSObject options = healthConnectOptions();
        options.put("customPermissions", new JSONArray().put("STEPS"));
        RecordingCall call = new RecordingCall("initConnection", options);

        new TerraPlugin().initConnection(call);

        assertNotInitialised(call);
    }

    @Test
    public void getUserIdBeforeInitTerraFails() {
        JSObject options = new JSObject();
        options.put("connection", "HEALTH_CONNECT");
        RecordingCall call = new RecordingCall("getUserId", options);

        new TerraPlugin().getUserId(call);

        assertNotInitialised(call);
        assertEquals(JSONObject.NULL, call.resolved.opt("userId"));
    }

    @Test
    public void dataRequestsBeforeInitTerraFail() {
        TerraPlugin plugin = new TerraPlugin();
        JSObject options = new JSObject();
        options.put("connection", "HEALTH_CONNECT");
        options.put("startDate", "2026-01-01T00:00:00Z");
        options.put("endDate", "2026-01-02T00:00:00Z");
        options.put("toWebhook", false);

        RecordingCall body = new RecordingCall("getBody", options);
        plugin.getBody(body);
        assertNotInitialised(body);

        RecordingCall activity = new RecordingCall("getActivity", options);
        plugin.getActivity(activity);
        assertNotInitialised(activity);

        RecordingCall daily = new RecordingCall("getDaily", options);
        plugin.getDaily(daily);
        assertNotInitialised(daily);

        RecordingCall nutrition = new RecordingCall("getNutrition", options);
        plugin.getNutrition(nutrition);
        assertNotInitialised(nutrition);

        RecordingCall sleep = new RecordingCall("getSleep", options);
        plugin.getSleep(sleep);
        assertNotInitialised(sleep);
    }

    @Test
    public void readGlucoseDataBeforeInitTerraFails() {
        RecordingCall call = new RecordingCall("readGlucoseData", new JSObject());

        new TerraPlugin().readGlucoseData(call);

        assertNotInitialised(call);
        assertEquals(JSONObject.NULL, call.resolved.opt("data"));
    }

    @Test
    public void initTerraResultReportsSdkErrors() {
        JSObject failure = TerraPlugin.initTerraResult(new TerraError("Invalid Dev ID"));
        assertFalse(failure.getBool("success"));
        assertEquals("Invalid Dev ID", failure.getString("error"));

        JSObject success = TerraPlugin.initTerraResult(null);
        assertTrue(success.getBool("success"));
        assertFalse(success.has("error"));
    }
}
