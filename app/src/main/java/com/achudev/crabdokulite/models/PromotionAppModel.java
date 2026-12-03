package com.achudev.crabdokulite.models;

public class PromotionAppModel {
    private String appName;
    private String infoText;
    private String buttonText;
    private String packageName;
    private String imageDrawableName;

    public PromotionAppModel(String appName, String infoText, String buttonText, String packageName, String imageDrawableName) {
        this.appName = appName;
        this.infoText = infoText;
        this.buttonText = buttonText;
        this.packageName = packageName;
        this.imageDrawableName = imageDrawableName;
    }

    public String getAppName() {
        return appName;
    }

    public String getInfoText() {
        return infoText;
    }

    public String getButtonText() {
        return buttonText;
    }

    public String getPackageName() {
        return packageName;
    }

    public String getImageDrawableName() {
        return imageDrawableName;
    }
}
