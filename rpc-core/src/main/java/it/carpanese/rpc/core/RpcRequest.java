package it.carpanese.rpc.core;

import com.google.gson.JsonElement;
import com.google.gson.JsonNull;

import javax.annotation.Nullable;

/**
 * JSON-RPC 2.0 Request
 *
 * Represents a remote procedure call request according to the JSON-RPC 2.0 specification.
 *
 * @see <a href="https://www.jsonrpc.org/specification">JSON-RPC 2.0 Specification</a>
 */
public class RpcRequest {

    private final String jsonrpc = "2.0";
    private final String method;
    private final JsonElement params;
    private final Object id;
    private final transient boolean explicitNullId;

    /**
     * Creates a new RPC request
     *
     * @param method The method name to call
     * @param params Object/array parameters; Java null omits the wire member
     * @param id The request ID (Java null creates a notification in this constructor)
     */
    public RpcRequest(String method, @Nullable JsonElement params, @Nullable Object id) {
        this(method, params, id, false);
    }

    RpcRequest(String method, @Nullable JsonElement params, @Nullable Object id, boolean explicitNullId) {
        if (method == null || method.isEmpty()) {
            throw new IllegalArgumentException("Method name cannot be null or empty");
        }
        this.method = method;
        this.params = params != null ? params : JsonNull.INSTANCE;
        this.id = id;
        this.explicitNullId = explicitNullId;
    }

    /**
     * Creates a new RPC request with auto-generated ID
     */
    public RpcRequest(String method, @Nullable JsonElement params) {
        this(method, params, System.currentTimeMillis());
    }

    /**
     * Creates a notification (no response expected)
     */
    public static RpcRequest notification(String method, @Nullable JsonElement params) {
        return new RpcRequest(method, params, null);
    }

    public String getJsonrpc() {
        return jsonrpc;
    }

    public String getMethod() {
        return method;
    }

    public JsonElement getParams() {
        return params;
    }

    @Nullable
    public Object getId() {
        return id;
    }

    /**
     * Check if this is a notification (no response expected).
     * An explicit null ID parsed from the wire is a request, not a notification.
     */
    public boolean isNotification() {
        return id == null && !explicitNullId;
    }

    @Override
    public String toString() {
        return String.format("RpcRequest{method='%s', id=%s}", method, id);
    }
}
