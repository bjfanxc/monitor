package com.ruoyi.system.device.adb;

import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.system.device.model.AdbDeviceInfo;

import java.util.ArrayList;
import java.util.List;

/**
 * ADB 命令输出解析工具
 *
 * @author ruoyi
 */
public final class AdbOutputParser
{
    private AdbOutputParser()
    {
    }

    /**
     * 解析 "adb devices -l" 输出，示例：
     * List of devices attached
     * emulator-5554          device product:a53x model:SM_A5360 device:a53x transport_id:1
     *
     * @param output adb devices -l 标准输出
     * @return 设备列表(包含 offline、unauthorized 等非在线状态设备)
     */
    public static List<AdbDeviceInfo> parseDevices(String output)
    {
        List<AdbDeviceInfo> devices = new ArrayList<>();
        if (StringUtils.isEmpty(output))
        {
            return devices;
        }
        String[] lines = output.split("\\r?\\n");
        for (String line : lines)
        {
            String trimmed = line.trim();
            // 跳过标题行、空行
            if (trimmed.isEmpty() || trimmed.startsWith("List of devices"))
            {
                continue;
            }
            String[] tokens = trimmed.split("\\s+");
            if (tokens.length < 2)
            {
                continue;
            }
            AdbDeviceInfo info = new AdbDeviceInfo();
            info.setSerial(tokens[0]);
            info.setState(tokens[1]);
            for (int i = 2; i < tokens.length; i++)
            {
                int idx = tokens[i].indexOf(':');
                if (idx <= 0)
                {
                    continue;
                }
                String key = tokens[i].substring(0, idx);
                String value = tokens[i].substring(idx + 1);
                switch (key)
                {
                    case "product":
                        info.setProduct(value);
                        break;
                    case "model":
                        info.setModel(value);
                        break;
                    case "device":
                        info.setDevice(value);
                        break;
                    case "transport_id":
                        info.setTransportId(value);
                        break;
                    default:
                        break;
                }
            }
            devices.add(info);
        }
        return devices;
    }

    /**
     * 解析 "wm size" 输出，例如 "Physical size: 1080x2400"
     */
    public static String parseWmSize(String output)
    {
        if (StringUtils.isEmpty(output))
        {
            return null;
        }
        for (String line : output.split("\\r?\\n"))
        {
            String trimmed = line.trim();
            if (trimmed.startsWith("Physical size:"))
            {
                return trimmed.substring("Physical size:".length()).trim();
            }
        }
        return null;
    }

    /**
     * 解析 "wm density" 输出，例如 "Physical density: 420"
     */
    public static String parseWmDensity(String output)
    {
        if (StringUtils.isEmpty(output))
        {
            return null;
        }
        for (String line : output.split("\\r?\\n"))
        {
            String trimmed = line.trim();
            if (trimmed.startsWith("Physical density:"))
            {
                return trimmed.substring("Physical density:".length()).trim();
            }
        }
        return null;
    }

    /**
     * getprop 输出去掉首尾空白；属性不存在时 adb 返回空字符串，统一转成 null
     */
    public static String parseGetProp(String output)
    {
        if (output == null)
        {
            return null;
        }
        String value = output.trim();
        return value.isEmpty() ? null : value;
    }
}