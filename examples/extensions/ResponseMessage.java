package wdee.examples.helpers;

// Helper used by ResponseTransformerExtensionWithHelperJava: listed under `helper-source-files`, so it is compiled into
// the JAR but not registered with WireMock.
public record ResponseMessage(String extensionName) {
    public String text() {
        return String.format("Response from %s using a Java record helper", extensionName);
    }
}
