package com.pupillabs.pupil;

import android.hardware.usb.UsbDevice;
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
                //'device_address':device_address,
                //'bus_number':bus_number,
                //'uid':'%s:%s'%(bus_number,device_address)})

    }

    public static List<UVCDeviceInfo> getDevices() {
        List<UVCDeviceInfo> retDevices = new ArrayList<UVCDeviceInfo>();
        List<UsbDevice> devices = MainActivity.mUSBMonitor.getDeviceList();
        for (UsbDevice device : devices) {
            UVCDeviceInfo _device = new UVCDeviceInfo();
            _device.name = device.getProductName();
            _device.manufacturer = device.getManufacturerName();
            _device.serialNumber = device.getSerialNumber();

            _device.idProduct = device.getProductId();
            _device.idVendor = device.getVendorId();
            //device.
            _device.uid = device.getDeviceName();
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
