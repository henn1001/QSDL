package app;

import static org.instancio.Select.all;

import app.shared.util.JsonUtil;
import org.instancio.Instancio;
import org.instancio.settings.Keys;
import org.instancio.settings.Mode;
import org.instancio.settings.Settings;
import tools.jackson.databind.node.ObjectNode;

public final class TestUtils {

    private TestUtils() {}

    public static <T> T getRandom(Class<T> type) {
        return Instancio.of(type)
                .withSettings(Settings.create()
                        .set(Keys.MODE, Mode.LENIENT)
                        .set(Keys.COLLECTION_MIN_SIZE, 1)
                        .set(Keys.COLLECTION_MAX_SIZE, 10)
                        .set(Keys.BEAN_VALIDATION_ENABLED, true))
                .set(all(ObjectNode.class), JsonUtil.mapper().createObjectNode().put("test", "data"))
                .create();
    }
}
