package com.pupillabs.pupil;

import android.hardware.usb.UsbDevice;
import android.text.TextUtils;
import android.util.Log;

import java.util.ArrayList;
import java.util.List;

public class JavaUVCDevicesBridge
{
    public static class UVCDeviceInfo {
        public String uid;
        public int idVendor;
        public int idProduct;

        public String name;
        public String manufacturer;
        public String serialNumber;

        public int device_address;

        public int bus_number;

                //'device_address':device_address,
                //'bus_number':bus_number,
                //'uid':'%s:%s'%(bus_number,device_address)})
    }

    public static int openDeviceAndGetFileDescriptor(UVCDeviceInfo deviceInfo) {
        List<UsbDevice> devices = MainActivity.mUSBMonitor.getDeviceList();
        for (UsbDevice device : devices) {
            final String name = device.getDeviceName();
            final String[] v = !TextUtils.isEmpty(name) ? name.split("/") : null;
            if (v != null) {
                int busnum = Integer.parseInt(v[v.length - 2]);
                int devnum = Integer.parseInt(v[v.length - 1]);
                if (deviceInfo.bus_number == busnum && deviceInfo.device_address == devnum) {
                    if (!MainActivity.mUSBMonitor.hasPermission(device)) {
                        MainActivity.mUSBMonitor.requestPermission(device);
                    } else {
                        USBMonitor.UsbControlBlock connection = MainActivity.mUSBMonitor.openDevice(device);
                        int fd = connection.getFileDescriptor();
                        return fd;
                    }
                }
            } else {
                if (deviceInfo.idVendor == device.getVendorId() && deviceInfo.idProduct == device.getProductId()) {
                    if (!MainActivity.mUSBMonitor.hasPermission(device)) {
                        MainActivity.mUSBMonitor.requestPermission(device);
                    } else {
                        USBMonitor.UsbControlBlock connection = MainActivity.mUSBMonitor.openDevice(device);
                        int fd = connection.getFileDescriptor();
                        return fd;
                    }
                }
            }
        }
        return -1;
    }

    public static List<UVCDeviceInfo> getDevices() {
        List<UVCDeviceInfo> retDevices = new ArrayList<UVCDeviceInfo>();
        List<UsbDevice> devices = MainActivity.mUSBMonitor.getDeviceList();
        for (UsbDevice device : devices) {
            UVCDeviceInfo _device = new UVCDeviceInfo();
            _device.name = device.getManufacturerName();
            _device.manufacturer = device.getManufacturerName();
            _device.serialNumber = device.getSerialNumber();

            _device.idProduct = device.getProductId();
            _device.idVendor = device.getVendorId();

            final String name = device.getDeviceName();
            final String[] v = !TextUtils.isEmpty(name) ? name.split("/") : null;
            int busnum = 0;
            int devnum = 0;
            if (v != null) {
                busnum = Integer.parseInt(v[v.length-2]);
                devnum = Integer.parseInt(v[v.length-1]);
            }
            _device.device_address = devnum;
            _device.bus_number = busnum;
            _device.uid = busnum + ":" + devnum;
            //product = desc.product or "unknown"
            //manufacturer = desc.manufacturer or "unknown"
            //serialNumber = desc.serialNumber or "unknown"
            //idProduct,idVendor = desc.idProduct,desc.idVendor
            //device_address = uvc.uvc_get_device_address(dev)
            //bus_number = uvc.uvc_get_bus_number(dev)
            //devices.append({'name':_to_str(product),
            //        'manufacturer':_to_str(manufacturer),
            //        'serialNumber':_to_str(serialNumber),
            //        'idProduct':idProduct,
            //        'idVendor':idVendor,
            //        'device_address':device_address,
            //        'bus_number':bus_number,
             //       'uid':'%s:%s'%(bus_number,device_address)})


            retDevices.add(_device);
        }

        return retDevices;
    }
}
