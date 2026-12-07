package co.tryterra.capacitor;

import co.tryterra.terra.TerraError;
import co.tryterra.terra.TerraManager;
import co.tryterra.terra.enums.Connections;
import co.tryterra.terra.enums.CustomPermissions;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.google.gson.Gson;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.HashSet;
import java.util.Objects;
import kotlin.Unit;
import org.json.JSONArray;
import org.json.JSONObject;

@CapacitorPlugin(name = "TerraCapacitor")
public class TerraPlugin extends Plugin {

    static final String NOT_INITIALISED_MESSAGE = "Terra is not initialised. Call initTerra first";
    static final String INVALID_CUSTOM_PERMISSIONS_MESSAGE = "Invalid customPermissions object. This must be a list of strings";

    private Terra implementation = new Terra();

    private Gson gson = new Gson();
    public TerraManager terra;

    @PluginMethod
    public void echo(PluginCall call) {
        String value = call.getString("value");
        JSObject ret = new JSObject();
        ret.put("value", implementation.echo(value));
        call.resolve(ret);
    }

    static Connections parseConnection(String connection) {
        if (connection == null) {
            return null;
        }
        switch (connection) {
            case "SAMSUNG":
                return Connections.SAMSUNG;
            case "HEALTH_CONNECT":
                return Connections.HEALTH_CONNECT;
            case "GOOGLE":
                // Deprecated: Google Fit is shut down. Kept so existing integrations keep working.
                return Connections.GOOGLE_FIT;
            case "FREESTYLE_LIBRE":
                return Connections.FREESTYLE_LIBRE;
            default:
                return null;
        }
    }

    static CustomPermissions parseCustomPermission(String customPermission) {
        switch (customPermission) {
            case "WORKOUT_TYPES":
                return CustomPermissions.WORKOUT_TYPE;
            case "ACTIVITY_SUMMARY":
                return CustomPermissions.ACTIVITY_SUMMARY;
            case "LOCATION":
                return CustomPermissions.LOCATION;
            case "CALORIES":
                return CustomPermissions.CALORIES;
            case "STEPS":
                return CustomPermissions.STEPS;
            case "HEART_RATE":
                return CustomPermissions.HEART_RATE;
            case "HEART_RATE_VARIABILITY":
                return CustomPermissions.HEART_RATE_VARIABILITY;
            case "VO2MAX":
                return CustomPermissions.VO2MAX;
            case "HEIGHT":
                return CustomPermissions.HEIGHT;
            case "ACTIVE_DURATIONS":
                return CustomPermissions.ACTIVE_DURATIONS;
            case "WEIGHT":
                return CustomPermissions.WEIGHT;
            case "FLIGHTS_CLIMBED":
                return CustomPermissions.FLIGHTS_CLIMBED;
            case "BMI":
                return CustomPermissions.BMI;
            case "BODY_FAT":
                return CustomPermissions.BODY_FAT;
            case "EXERCISE_DISTANCE":
                return CustomPermissions.EXERCISE_DISTANCE;
            case "GENDER":
                return CustomPermissions.GENDER;
            case "DATE_OF_BIRTH":
                return CustomPermissions.DATE_OF_BIRTH;
            case "BASAL_ENERGY_BURNED":
                return CustomPermissions.BASAL_ENERGY_BURNED;
            case "SWIMMING_SUMMARY":
                return CustomPermissions.SWIMMING_SUMMARY;
            case "RESTING_HEART_RATE":
                return CustomPermissions.RESTING_HEART_RATE;
            case "BLOOD_PRESSURE":
                return CustomPermissions.BLOOD_PRESSURE;
            case "BLOOD_GLUCOSE":
                return CustomPermissions.BLOOD_GLUCOSE;
            case "BODY_TEMPERATURE":
                return CustomPermissions.BODY_TEMPERATURE;
            case "MINDFULNESS":
                return CustomPermissions.MINDFULNESS;
            case "LEAN_BODY_MASS":
                return CustomPermissions.LEAN_BODY_MASS;
            case "OXYGEN_SATURATION":
                return CustomPermissions.OXYGEN_SATURATION;
            case "SLEEP_ANALYSIS":
                return CustomPermissions.SLEEP_ANALYSIS;
            case "RESPIRATORY_RATE":
                return CustomPermissions.RESPIRATORY_RATE;
            case "NUTRITION_SODIUM":
                return CustomPermissions.NUTRITION_SODIUM;
            case "NUTRITION_PROTEIN":
                return CustomPermissions.NUTRITION_PROTEIN;
            case "NUTRITION_CARBOHYDRATES":
                return CustomPermissions.NUTRITION_CARBOHYDRATES;
            case "NUTRITION_FIBRE":
                return CustomPermissions.NUTRITION_FIBRE;
            case "NUTRITION_FAT_TOTAL":
                return CustomPermissions.NUTRITION_FAT_TOTAL;
            case "NUTRITION_SUGAR":
                return CustomPermissions.NUTRITION_SUGAR;
            case "NUTRITION_VITAMIN_C":
                return CustomPermissions.NUTRITION_VITAMIN_C;
            case "NUTRITION_VITAMIN_A":
                return CustomPermissions.NUTRITION_VITAMIN_A;
            case "NUTRITION_CALORIES":
                return CustomPermissions.NUTRITION_CALORIES;
            case "NUTRITION_WATER":
                return CustomPermissions.NUTRITION_WATER;
            case "NUTRITION_CHOLESTEROL":
                return CustomPermissions.NUTRITION_CHOLESTEROL;
            default:
                return null;
        }
    }

    /**
     * Maps the raw customPermissions value to SDK permissions. Missing or null means no custom
     * permissions. Unknown names are skipped. Returns null when the value is not a list of strings.
     */
    static HashSet<CustomPermissions> parseCustomPermissions(Object raw) {
        HashSet<CustomPermissions> permissions = new HashSet<>();
        if (raw == null || raw == JSONObject.NULL) {
            return permissions;
        }
        if (!(raw instanceof JSONArray)) {
            return null;
        }
        JSONArray names = (JSONArray) raw;
        for (int i = 0; i < names.length(); i++) {
            Object name = names.opt(i);
            if (!(name instanceof String)) {
                return null;
            }
            CustomPermissions permission = parseCustomPermission((String) name);
            if (permission != null) {
                permissions.add(permission);
            }
        }
        return permissions;
    }

    static JSObject initTerraResult(TerraError error) {
        JSObject res = new JSObject();
        res.put("success", error == null);
        if (error != null) {
            res.put("error", error.getMessage());
        }
        return res;
    }

    /** Resolves the call with a not-initialised error and returns false when initTerra has not succeeded. */
    private boolean requireTerra(PluginCall call, JSObject res) {
        if (this.terra != null) {
            return true;
        }
        res.put("success", false);
        res.put("error", NOT_INITIALISED_MESSAGE);
        call.resolve(res);
        return false;
    }

    @PluginMethod
    public void initTerra(PluginCall call) {
        String devId = call.getString("devId");
        JSObject res = new JSObject();
        if (devId == null) {
            res.put("success", false);
            res.put("error", "Invalid devId passed");
            call.resolve(res);
            return;
        }

        co.tryterra.terra.Terra.Companion.instance(
            devId,
            call.getString("referenceId"),
            Objects.requireNonNull(this.getContext()),
            (terraManager, error) -> {
                this.terra = terraManager;
                call.resolve(initTerraResult(error));
                return Unit.INSTANCE;
            }
        );
    }

    @PluginMethod
    public void initConnection(PluginCall call) {
        JSObject res = new JSObject();

        String connection = call.getString("connection");
        String token = call.getString("token");
        if (connection == null || parseConnection(connection) == null) {
            res.put("success", false);
            res.put("error", "Invalid connection provided");
            call.resolve(res);
            return;
        }

        if (token == null) {
            res.put("success", false);
            res.put("error", "Invalid token provided");
            call.resolve(res);
            return;
        }

        boolean schedulerOn = Boolean.TRUE.equals(call.getBoolean("schedulerOn"));
        HashSet<CustomPermissions> cPermissions = parseCustomPermissions(call.getData().opt("customPermissions"));
        if (cPermissions == null) {
            res.put("success", false);
            res.put("error", INVALID_CUSTOM_PERMISSIONS_MESSAGE);
            call.resolve(res);
            return;
        }

        String startIntent = call.getString("startIntent");

        if (!requireTerra(call, res)) {
            return;
        }

        this.terra.initConnection(
            Objects.requireNonNull(parseConnection(connection)),
            token,
            Objects.requireNonNull(this.getContext()),
            cPermissions,
            schedulerOn,
            startIntent,
            (success, error) -> {
                res.put("success", success);
                if (error != null) {
                    res.put("error", error.getMessage());
                }
                call.resolve(res);
                return Unit.INSTANCE;
            }
        );
    }

    @PluginMethod
    public void getUserId(PluginCall call) {
        String connection = call.getString("connection");
        JSObject res = new JSObject();
        if (connection == null || parseConnection(connection) == null) {
            res.put("success", false);
            res.put("userId", null);
            call.resolve(res);
            return;
        }

        if (this.terra == null) {
            res.put("success", false);
            res.put("userId", JSONObject.NULL);
            res.put("error", NOT_INITIALISED_MESSAGE);
            call.resolve(res);
            return;
        }

        res.put("success", true);
        res.put("userId", this.terra.getUserId(Objects.requireNonNull(parseConnection(connection))));
        call.resolve(res);
    }

    @PluginMethod
    public void getAthlete(PluginCall call) {
        call.unimplemented("Unimplemented function for Android");
    }

    @PluginMethod
    public void getBody(PluginCall call) {
        JSObject res = new JSObject();

        String connection = call.getString("connection");
        if (connection == null || parseConnection(connection) == null) {
            res.put("success", false);
            res.put("error", "Invalid connection provided");
            call.resolve(res);
            return;
        }
        boolean toWebhook = Boolean.TRUE.equals(call.getBoolean("toWebhook"));

        Instant startDate = call.getString("startDate") == null ? null : Instant.parse(call.getString("startDate"));
        if (startDate == null) {
            res.put("success", false);
            res.put("error", "Start date required");
            call.resolve(res);
            return;
        }

        Instant endDate = call.getString("endDate") == null ? startDate.plus(1, ChronoUnit.DAYS) : Instant.parse(call.getString("endDate"));

        if (!requireTerra(call, res)) {
            return;
        }

        this.terra.getBody(
            Objects.requireNonNull(parseConnection(connection)),
            Date.from(startDate),
            Date.from(endDate),
            toWebhook,
            (success, data, error) -> {
                res.put("success", success);
                if (data != null) {
                    res.put("data", gson.toJson(data));
                }
                if (error != null) {
                    res.put("error", error.getMessage());
                }
                call.resolve(res);
                return Unit.INSTANCE;
            }
        );
    }

    @PluginMethod
    public void getActivity(PluginCall call) {
        JSObject res = new JSObject();

        String connection = call.getString("connection");
        if (connection == null || parseConnection(connection) == null) {
            res.put("success", false);
            res.put("error", "Invalid connection provided");
            call.resolve(res);
            return;
        }
        boolean toWebhook = Boolean.TRUE.equals(call.getBoolean("toWebhook"));

        Instant startDate = call.getString("startDate") == null ? null : Instant.parse(call.getString("startDate"));
        if (startDate == null) {
            res.put("success", false);
            res.put("error", "Start date required");
            call.resolve(res);
            return;
        }

        Instant endDate = call.getString("endDate") == null ? startDate.plus(1, ChronoUnit.DAYS) : Instant.parse(call.getString("endDate"));

        if (!requireTerra(call, res)) {
            return;
        }

        this.terra.getActivity(
            Objects.requireNonNull(parseConnection(connection)),
            Date.from(startDate),
            Date.from(endDate),
            toWebhook,
            (success, data, error) -> {
                res.put("success", success);
                if (data != null) {
                    res.put("data", gson.toJson(data));
                }
                if (error != null) {
                    res.put("error", error.getMessage());
                }
                call.resolve(res);
                return Unit.INSTANCE;
            }
        );
    }

    @PluginMethod
    public void getDaily(PluginCall call) {
        JSObject res = new JSObject();

        String connection = call.getString("connection");
        if (connection == null || parseConnection(connection) == null) {
            res.put("success", false);
            res.put("error", "Invalid connection provided");
            call.resolve(res);
            return;
        }
        boolean toWebhook = Boolean.TRUE.equals(call.getBoolean("toWebhook"));

        Instant startDate = call.getString("startDate") == null ? null : Instant.parse(call.getString("startDate"));
        if (startDate == null) {
            res.put("success", false);
            res.put("error", "Start date required");
            call.resolve(res);
            return;
        }

        Instant endDate = call.getString("endDate") == null ? startDate.plus(1, ChronoUnit.DAYS) : Instant.parse(call.getString("endDate"));

        if (!requireTerra(call, res)) {
            return;
        }

        this.terra.getDaily(
            Objects.requireNonNull(parseConnection(connection)),
            Date.from(startDate),
            Date.from(endDate),
            toWebhook,
            (success, data, error) -> {
                res.put("success", success);
                if (data != null) {
                    res.put("data", gson.toJson(data));
                }
                if (error != null) {
                    res.put("error", error.getMessage());
                }
                call.resolve(res);
                return Unit.INSTANCE;
            }
        );
    }

    @PluginMethod
    public void getNutrition(PluginCall call) {
        JSObject res = new JSObject();

        String connection = call.getString("connection");
        if (connection == null || parseConnection(connection) == null) {
            res.put("success", false);
            res.put("error", "Invalid connection provided");
            call.resolve(res);
            return;
        }
        boolean toWebhook = Boolean.TRUE.equals(call.getBoolean("toWebhook"));

        Instant startDate = call.getString("startDate") == null ? null : Instant.parse(call.getString("startDate"));
        if (startDate == null) {
            res.put("success", false);
            res.put("error", "Start date required");
            call.resolve(res);
            return;
        }

        Instant endDate = call.getString("endDate") == null ? startDate.plus(1, ChronoUnit.DAYS) : Instant.parse(call.getString("endDate"));

        if (!requireTerra(call, res)) {
            return;
        }

        this.terra.getNutrition(
            Objects.requireNonNull(parseConnection(connection)),
            Date.from(startDate),
            Date.from(endDate),
            toWebhook,
            (success, data, error) -> {
                res.put("success", success);
                if (data != null) {
                    res.put("data", gson.toJson(data));
                }
                if (error != null) {
                    res.put("error", error.getMessage());
                }
                call.resolve(res);
                return Unit.INSTANCE;
            }
        );
    }

    @PluginMethod
    public void getSleep(PluginCall call) {
        JSObject res = new JSObject();

        String connection = call.getString("connection");
        if (connection == null || parseConnection(connection) == null) {
            res.put("success", false);
            res.put("error", "Invalid connection provided");
            call.resolve(res);
            return;
        }
        boolean toWebhook = Boolean.TRUE.equals(call.getBoolean("toWebhook"));

        Instant startDate = call.getString("startDate") == null ? null : Instant.parse(call.getString("startDate"));
        if (startDate == null) {
            res.put("success", false);
            res.put("error", "Start date required");
            call.resolve(res);
            return;
        }

        Instant endDate = call.getString("endDate") == null ? startDate.plus(1, ChronoUnit.DAYS) : Instant.parse(call.getString("endDate"));

        if (!requireTerra(call, res)) {
            return;
        }

        this.terra.getSleep(
            Objects.requireNonNull(parseConnection(connection)),
            Date.from(startDate),
            Date.from(endDate),
            toWebhook,
            (success, data, error) -> {
                res.put("success", success);
                if (data != null) {
                    res.put("data", gson.toJson(data));
                }
                if (error != null) {
                    res.put("error", error.getMessage());
                }
                call.resolve(res);
                return Unit.INSTANCE;
            }
        );
    }

    @PluginMethod
    public void getMenstruation(PluginCall call) {
        call.unimplemented("Unimplemented function for Android");
    }

    @PluginMethod
    public void readGlucoseData(PluginCall call) {
        if (this.terra == null) {
            JSObject res = new JSObject();
            res.put("success", false);
            res.put("data", JSONObject.NULL);
            res.put("error", NOT_INITIALISED_MESSAGE);
            call.resolve(res);
            return;
        }
        this.terra.readGlucoseData((details) -> {
            JSObject res = new JSObject();
            call.resolve(res.put("data", gson.toJson(details)));
            return Unit.INSTANCE;
        });
    }

    @PluginMethod
    public void activateSensor(PluginCall call) {
        call.unimplemented("Unimplemented function for Android");
    }
}
