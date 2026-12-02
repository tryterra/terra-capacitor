package co.tryterra.capacitor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import co.tryterra.terra.enums.Connections;
import org.junit.Test;

public class TerraPluginTest {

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
}
