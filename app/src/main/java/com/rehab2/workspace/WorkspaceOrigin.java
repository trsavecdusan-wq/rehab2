package com.rehab2.workspace;

import java.net.URI;

/** v1, no network. A private build may pin ONE reviewed test origin.
 * A different setting, credential or role can never enable public service. */
public final class WorkspaceOrigin {
    private WorkspaceOrigin() {}
    public static boolean allowed(String origin, String production, boolean debug, String pin) {
        try {
            URI u = URI.create(origin);
            String host = u.getHost();
            if (host == null || !"https".equals(u.getScheme()) || host.endsWith(".") ||
                u.getRawUserInfo()!=null || u.getRawQuery()!=null || u.getRawFragment()!=null ||
                !u.getRawPath().isEmpty() || u.getPort()==0 || u.getPort()>65535 ||
                host.equalsIgnoreCase(URI.create(production).getHost())) return false;
            if (debug) return true;
            return pin!=null && !pin.isEmpty() && origin.equals(pin) &&
                pin.equals("https://"+host) && host.contains(".") &&
                host.matches("[a-z0-9][a-z0-9.-]*[a-z]") && host.length()<=253;
        } catch (IllegalArgumentException | NullPointerException invalid) { return false; }
    }
}
