import com.rehab2.data.OutboxScope;
import org.json.JSONObject;

/** Exercise the compiled Android policy with synthetic records, without a network or keystore. */
public final class OutboxScopeTest {
    private static int checked;
    private static void expect(OutboxScope scope, JSONObject record, String expected) {
        String before = record.toString();
        if (!expected.equals(scope.state(record)) || !before.equals(record.toString()))
            throw new AssertionError("Unexpected disposition or mutation at " + checked);
        checked++;
    }

    public static void main(String[] args) {
        OutboxScope original = new OutboxScope("device-a", 7, "catalog-a", "inventory-a");
        JSONObject event = new JSONObject().put("eventId", "synthetic");
        JSONObject row = original.pending("shared", 1, event);
        if (event.length() != 1 || row.getJSONObject("event").has("scope")) throw new AssertionError();
        expect(original, row, "pending");
        JSONObject saved = new JSONObject(row.toString());
        expect(new OutboxScope("device-a", 7, "catalog-a", "inventory-a"), saved, "pending");
        expect(new OutboxScope("device-b", 7, "catalog-a", "inventory-a"), saved, "conflict");
        expect(new OutboxScope("device-a", 9, "catalog-a", "inventory-a"), saved, "conflict");
        expect(new OutboxScope("device-a", 7, "catalog-b", "inventory-a"), saved, "conflict");
        expect(new OutboxScope("device-a", 7, "catalog-a", "inventory-b"), saved, "conflict");
        for (Object invalid : new Object[] {7.5, "7", false, JSONObject.NULL}) {
            saved.getJSONObject("scope").put("permission", invalid);
            expect(original, saved, "conflict");
        }
        saved.remove("scope");
        expect(original, saved, "conflict");
        for (String state : new String[] {"conflict", "sent", "received", "cursor"})
            expect(original, saved.put("state", state), state);
        expect(original, row, "pending");
        System.out.println("OutboxScope OK " + checked + " checks");
    }
}
