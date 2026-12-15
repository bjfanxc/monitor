package com.ruoyi.system.service;

import com.ruoyi.system.domain.vo.MonitorDeviceVo;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * 模拟器设备管理服务
 *
 * @author ruoyi
 */
public interface IMonitorDeviceService
{
    /**
     * 获取当前 ADB 识别到的全部设备(含离线设备，online 字段区分状态)
     */
    List<MonitorDeviceVo> listDevices();

    /**
     * 获取全部 MuMu 实例(包含未启动实例)，并合并 ADB 在线状态与详情
     */
    List<MonitorDeviceVo> listEmulators();

    /**
     * 获取单台设备详细信息，设备离线时抛出业务异常
     */
    MonitorDeviceVo getDeviceInfo(String serial);

    /**
     * 获取单台设备连接状态
     */
    MonitorDeviceVo getDeviceStatus(String serial);

    /**
     * 判断设备是否在线
     */
    boolean isOnline(String serial);

    /**
     * 获取设备截图 PNG 字节数据
     */
    byte[] screenshot(String serial);

    /**
     * 重启设备 Android 系统(adb reboot，区别于 MuMu 模拟器进程重启)，异步执行
     */
    void rebootAndroid(String serial);

    /**
     * 安装 APK，异步执行，方法在任务提交后立即返回
     */
    void installApk(String serial, MultipartFile file);

    /**
     * 启动指定下标的 MuMu 实例
     */
    void startEmulator(int index);

    /**
     * 启动全部未运行的 MuMu 实例，异步执行
     */
    void startAllEmulators();

    /**
     * 关闭指定下标的 MuMu 实例(MuMu 进程级关闭)
     */
    void shutdownEmulator(int index);

    /**
     * 重启指定下标的 MuMu 实例(MuMu 进程级重启)
     */
    void restartEmulator(int index);

    /**
     * 向指定设备发送点击事件(坐标基于设备原始分辨率)
     */
    void tap(String serial, int x, int y);

    /**
     * 向指定设备发送滑动事件，duration 单位为毫秒
     */
    void swipe(String serial, int x1, int y1, int x2, int y2, int duration);

    /**
     * 向指定设备发送系统按键事件，支持 BACK、HOME、RECENTS
     */
    void keyEvent(String serial, String key);

    /**
     * 向指定设备注入文本输入，仅支持 ASCII 可打印字符
     */
    void inputText(String serial, String text);
}