package com.achudev.crabdokulite.util;

import android.content.Context;
import android.content.pm.PackageManager;

import com.achudev.crabdokulite.interfaces.IMyGameConsts;
import com.achudev.crabdokulite.models.PromotionAppModel;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class GameUtil implements IMyGameConsts {

    public static List<PromotionAppModel> getPromotions(Context context) {

        List<PromotionAppModel> filteredList = new ArrayList<>();

        for (PromotionAppModel promo : PROMOTIONS) {
            if (!isAppInstalled(context, promo.getPackageName())) {
                filteredList.add(promo);
            }
        }
        return filteredList;
    }

    public static int getRandomInt(int len) {
        return new Random().nextInt(len);
    }

    // Check if a specific package is installed
    public static boolean isAppInstalled(Context context, String packageName) {
        try {
            context.getPackageManager().getPackageInfo(packageName, 0);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

}
