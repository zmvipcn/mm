package cn.zmvip.z888.model;

import com.google.gson.Gson;
import com.google.gson.annotations.SerializedName;

public class WebSocketMessage {
    
    public static final String TYPE_NEW_MESSAGE = "new_message";
    public static final String TYPE_FRIEND_REQUEST = "friend_request";
    public static final String TYPE_FRIEND_ACCEPTED = "friend_accepted";
    public static final String TYPE_NOTIFICATION = "notification";
    public static final String TYPE_PING = "ping";
    public static final String TYPE_PONG = "pong";
    
    @SerializedName("type")
    private String type;
    
    @SerializedName("data")
    private Object data;
    
    @SerializedName("timestamp")
    private long timestamp;
    
    public WebSocketMessage() {
        this.timestamp = System.currentTimeMillis();
    }
    
    public WebSocketMessage(String type, Object data) {
        this.type = type;
        this.data = data;
        this.timestamp = System.currentTimeMillis();
    }
    
    public String getType() {
        return type;
    }
    
    public void setType(String type) {
        this.type = type;
    }
    
    public Object getData() {
        return data;
    }
    
    public void setData(Object data) {
        this.data = data;
    }
    
    public long getTimestamp() {
        return timestamp;
    }
    
    public void setTimestamp(long timestamp) {
        this.timestamp = timestamp;
    }
    
    public String toJson() {
        return new Gson().toJson(this);
    }
    
    public static WebSocketMessage fromJson(String json) {
        return new Gson().fromJson(json, WebSocketMessage.class);
    }
    
    public static class NewMessageData {
        @SerializedName("friend_id")
        private int friendId;
        
        @SerializedName("message")
        private ChatMessage message;
        
        public NewMessageData(int friendId, ChatMessage message) {
            this.friendId = friendId;
            this.message = message;
        }
        
        public int getFriendId() {
            return friendId;
        }
        
        public void setFriendId(int friendId) {
            this.friendId = friendId;
        }
        
        public ChatMessage getMessage() {
            return message;
        }
        
        public void setMessage(ChatMessage message) {
            this.message = message;
        }
    }
}
