package me.model.arsenalWorkshop.airsupport;

public record AirSupportRequestResult(boolean accepted, String message) {

    public static AirSupportRequestResult accepted(String message) {
        return new AirSupportRequestResult(true, message);
    }

    public static AirSupportRequestResult rejected(String message) {
        return new AirSupportRequestResult(false, message);
    }
}
