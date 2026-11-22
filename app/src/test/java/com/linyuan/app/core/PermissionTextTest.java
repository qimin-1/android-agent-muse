package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 权限标签的行为测试。 */
public class PermissionTextTest {

    @Test
    public void locationGrantedIsExact() {
        assertEquals("位置权限已授权", PermissionText.locationGranted());
    }

    @Test
    public void activityGrantedIsExact() {
        assertEquals("运动权限已授权", PermissionText.activityGranted());
    }

    @Test
    public void smsGrantedIsExact() {
        assertEquals("短信权限已授权", PermissionText.smsGranted());
    }

    @Test
    public void contactsGrantedIsExact() {
        assertEquals("联系人权限已授权", PermissionText.contactsGranted());
    }

    @Test
    public void calendarGrantedIsExact() {
        assertEquals("日历权限已授权", PermissionText.calendarGranted());
    }

    @Test
    public void callLogGrantedIsExact() {
        assertEquals("通话记录权限已授权", PermissionText.callLogGranted());
    }
}