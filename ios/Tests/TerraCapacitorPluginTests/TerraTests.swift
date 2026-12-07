import Capacitor
import TerraiOS
import XCTest

@testable import TerraCapacitorPlugin

class TerraTests: XCTestCase {
    func testEcho() {
        let implementation = TerraCapacitor()
        let value = "Hello, World!"

        XCTAssertEqual(value, implementation.echo(value))
    }

    func testConnectionMapsSupportedNamesOnly() {
        XCTAssertEqual(TerraMappings.connection("APPLE_HEALTH"), .APPLE_HEALTH)
        XCTAssertEqual(TerraMappings.connection("FREESTYLE_LIBRE"), .FREESTYLE_LIBRE)
        XCTAssertNil(TerraMappings.connection("GOOGLE"))
        XCTAssertNil(TerraMappings.connection("HEALTH_CONNECT"))
        XCTAssertNil(TerraMappings.connection(nil))
    }

    func testCustomPermissionsSkipUnknownNames() {
        let permissions = TerraMappings.customPermissions(["STEPS", "WORKOUT_TYPES", "NOT_A_PERMISSION"])

        XCTAssertEqual(permissions, [.STEPS, .WORKOUT_TYPE])
    }

    func testRawCustomPermissionsTreatMissingAsEmpty() {
        XCTAssertEqual(TerraMappings.customPermissions(raw: nil), [])
        XCTAssertEqual(TerraMappings.customPermissions(raw: NSNull()), [])
    }

    func testRawCustomPermissionsRejectNonLists() {
        XCTAssertNil(TerraMappings.customPermissions(raw: ["STEPS": true]))
        XCTAssertNil(TerraMappings.customPermissions(raw: "STEPS"))
        XCTAssertNil(TerraMappings.customPermissions(raw: ["STEPS", 1] as [Any]))
        XCTAssertEqual(TerraMappings.customPermissions(raw: ["STEPS"]), [.STEPS])
    }

    func testInitConnectionRejectsNonListCustomPermissions() {
        let result = resolve(TerraPlugin().initConnection, [
            "connection": "APPLE_HEALTH",
            "token": "token",
            "customPermissions": ["STEPS": true]
        ])

        XCTAssertEqual(result?["success"] as? Bool, false)
        XCTAssertEqual(result?["error"] as? String, TerraMappings.invalidCustomPermissionsMessage)
    }

    func testCallsBeforeInitTerraFail() {
        let plugin = TerraPlugin()
        let fetchOptions: [String: Any] = [
            "connection": "APPLE_HEALTH",
            "startDate": Date(timeIntervalSince1970: 1_767_225_600),
            "endDate": Date(timeIntervalSince1970: 1_767_312_000),
            "toWebhook": false
        ]
        let calls: KeyValuePairs<String, ((CAPPluginCall) -> Void, [String: Any])> = [
            "initConnection": (plugin.initConnection, ["connection": "APPLE_HEALTH", "token": "token", "customPermissions": ["STEPS"]]),
            "getUserId": (plugin.getUserId, ["connection": "APPLE_HEALTH"]),
            "getBody": (plugin.getBody, fetchOptions),
            "getActivity": (plugin.getActivity, fetchOptions),
            "getDaily": (plugin.getDaily, fetchOptions),
            "getNutrition": (plugin.getNutrition, fetchOptions),
            "getSleep": (plugin.getSleep, fetchOptions),
            "getMenstruation": (plugin.getMenstruation, fetchOptions),
            "getAthlete": (plugin.getAthlete, ["connection": "APPLE_HEALTH", "toWebhook": false]),
            "readGlucoseData": (plugin.readGlucoseData, [:]),
            "activateSensor": (plugin.activateSensor, [:])
        ]

        for (name, (method, options)) in calls {
            let result = resolve(method, options)
            XCTAssertEqual(result?["success"] as? Bool, false, name)
            XCTAssertEqual(result?["error"] as? String, TerraMappings.notInitialisedMessage, name)
        }
    }

    func testErrorMessages() {
        XCTAssertEqual(TerraMappings.message(for: .InvalidDevID), "Invalid Dev ID")
        XCTAssertEqual(TerraMappings.message(for: .NoInternet), "No Internet")
    }

    private func resolve(_ method: (CAPPluginCall) -> Void, _ options: [String: Any]) -> [String: Any]? {
        var resolved: [String: Any]?
        guard let call = CAPPluginCall(
            callbackId: "callback",
            methodName: "test",
            // The bridge hands plugins JS-typed values; WKWebView delivers JS Dates as Date.
            options: JSTypes.coerceDictionaryToJSObject(options) ?? [:],
            success: { result, _ in resolved = result?.data },
            error: { _ in XCTFail("Call was rejected") }
        ) else {
            XCTFail("Could not create call")
            return nil
        }
        method(call)
        return resolved
    }
}
