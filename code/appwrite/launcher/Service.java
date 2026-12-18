package io.openruntimes.java;

/**
 * One jar of the v2.0.0 release and the local port it listens on.
 *
 * @param name the service's name, which is also its data folder
 * @param jar the release asset's file name
 * @param sha256 the asset's SHA-256, so a changed or cut-off download is never started
 * @param port the port on 127.0.0.1 the service listens on
 */
record Service(String name, String jar, String sha256, int port) {

    static final Service MONOLITH = new Service(
            "monolith", "gym-membership-2.0.0.jar",
            "5fe9602f9b92f43146a4ac2b198405c8a69610dd95137cc92b24705efa2d81d2", 8080);
    static final Service GATEWAY = new Service(
            "gateway", "gateway-2.0.0.jar",
            "86435864d6c984f853f308b42bafaa7d76d70c97d76326cef54edeadfc6e1e89", 8080);
    static final Service MEMBER = new Service(
            "member", "member-2.0.0.jar",
            "02f67c5d0e70cdd97520de41bd268df07dd9b5ef7fb041d99be32a965cc14814", 8081);
    static final Service MEMBERSHIP = new Service(
            "membership", "membership-2.0.0.jar",
            "c283b277608c8af8a99612e14cee6fc27f17825f07308d0deb48bc3225a8623c", 8082);
    static final Service SCHEDULING = new Service(
            "scheduling", "scheduling-2.0.0.jar",
            "603117df7106d121ec262fd9114a803c572274cfa93b27b7fc285e8df80db2b1", 8084);
    static final Service BILLING = new Service(
            "billing", "billing-2.0.0.jar",
            "4eadb8876548d861d83b934264d2174b6fd30b9ac26fa147b6aac9aec1f8e23c", 8085);

    String address() {
        return "http://127.0.0.1:" + port;
    }
}
