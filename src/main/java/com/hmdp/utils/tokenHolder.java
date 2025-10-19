package com.hmdp.utils;

import com.hmdp.dto.UserDTO;

public class tokenHolder {
    private static final ThreadLocal<String> tl = new ThreadLocal<>();

    public static void saveToken(String str){
        tl.set(str);
    }

    public static String getToken(){
        return tl.get();
    }

    public static void removeToken(){
        tl.remove();
    }
}
