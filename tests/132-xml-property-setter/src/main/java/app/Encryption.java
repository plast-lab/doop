package app;
// Test 132: configured in spring/app.xml. The container sets the secretKey
// property through setSecretKey, which derives the cipher's key.
public class Encryption {
    private byte[] key;
    private String algorithm = "AES";

    public void setSecretKey(String secretKey) { this.key = Keys.derive(secretKey); }
    public void setAlgorithm(String algorithm) { this.algorithm = algorithm; }
    public void setUnused(String unused) { }
}
