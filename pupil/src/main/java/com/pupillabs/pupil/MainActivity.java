/*
 *  UVCCamera
 *  library and sample to access to UVC web camera on non-rooted Android device
 *
 * Copyright (c) 2014-2017 saki t_saki@serenegiant.com
 *
 *  Licensed under the Apache License, Version 2.0 (the "License");
 *  you may not use this file except in compliance with the License.
 *   You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 *   Unless required by applicable law or agreed to in writing, software
 *   distributed under the License is distributed on an "AS IS" BASIS,
 *   WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *   See the License for the specific language governing permissions and
 *   limitations under the License.
 *
 *  All files in the folder are under this Apache License, Version 2.0.
 *  Files in the libjpeg-turbo, libusb, libuvc, rapidjson folder
 *  may have a different license, see the respective files.
 */

package com.pupillabs.pupil;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.hardware.usb.UsbDevice;
import android.os.Bundle;
import android.os.Message;
import android.util.Log;
import android.view.Surface;
import android.widget.CompoundButton;
import android.widget.ImageView;
import android.widget.Toast;
import android.widget.ToggleButton;

import com.chaquo.python.PyObject;
import com.chaquo.python.Python;
import com.chaquo.python.android.AndroidPlatform;
import com.serenegiant.common.BaseActivity;
import com.serenegiant.usb.CameraDialog;
import com.serenegiant.usb.IFrameCallback;
import com.serenegiant.usb.USBMonitor;
import com.serenegiant.usb.USBMonitor.OnDeviceConnectListener;
import com.serenegiant.usb.USBMonitor.UsbControlBlock;
import com.serenegiant.usb.UVCCamera;
//import com.serenegiant.usbcameracommon.UVCCameraHandlerMultiSurface;
import com.pupillabs.pupil.MyCallbackListener;
//import com.serenegiant.widget.UVCCameraTextureView;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.msgpack.core.MessagePack;
import org.msgpack.core.MessageUnpacker;
import org.msgpack.value.ValueType;
import org.opencv.android.OpenCVLoader;
import org.opencv.android.Utils;
import org.opencv.core.Mat;
import org.opencv.core.Point;
import org.opencv.core.Scalar;
import org.opencv.imgproc.Imgproc;
import org.zeromq.SocketType;
import org.zeromq.ZContext;
import org.zeromq.ZMQ;
import org.zeromq.ZMsg;

/**
 * Show side by side view from two camera.
 * You cane record video images from both camera, but secondarily started recording can not record
 * audio because of limitation of Android AudioRecord(only one instance of AudioRecord is available
 * on the device) now.
 */
public final class MainActivity extends BaseActivity implements CameraDialog.CameraDialogParent {

	private static final boolean DEBUG = true;	// FIXME set false when production
	private static final String TAG = "MainActivity";

	private static final float[] BANDWIDTH_FACTORS = { 0.5f, 0.5f };

	// for accessing USB and USB camera
	public static USBMonitor mUSBMonitor;

	private ToggleButton mCameraButton;

	private static final boolean USE_SURFACE_ENCODER = false;
	private static final int PREVIEW_WIDTH = 640;
	private static final int PREVIEW_HEIGHT = 480;
	private static final int PREVIEW_MODE = 1;

	//private UVCCameraHandlerMultiSurface mCameraHandler;

	PyObject pupilLabs_pythonModule;

	ImageView imageView;

	ExecutorService executor;

	@Override
	protected void onCreate(final Bundle savedInstanceState) {
		super.onCreate(savedInstanceState);
		//setContentView(R.layout.activity_main);

		setContentView(R.layout.activity_main);
		mCameraButton = findViewById(R.id.camera_button);
		mCameraButton.setOnCheckedChangeListener(mOnCheckedChangeListener);

		mUSBMonitor = new USBMonitor(this, mOnDeviceConnectListener);

		imageView = this.findViewById(R.id.result_view);

		if (OpenCVLoader.initLocal()) {
			Log.i("OpenCV", "OpenCV loaded successfully");
		} else {
			Log.e("OpenCV", "OpenCV initialization failed!");
		}

		executor = Executors.newSingleThreadExecutor();

	}

	public static Object unpackDynamic(MessageUnpacker unpacker) throws IOException {
		ValueType type = unpacker.getNextFormat().getValueType();
		switch (type) {
			case NIL:
				unpacker.unpackNil();
				return null;
			case BOOLEAN:
				return unpacker.unpackBoolean();
			case INTEGER:
				// Use unpackLong() to safely handle both 32-bit and 64-bit ints
				return unpacker.unpackLong();
			case FLOAT:
				return unpacker.unpackDouble();
			case STRING:
				return unpacker.unpackString();
			case BINARY:
				int len = unpacker.unpackBinaryHeader();
				return unpacker.readPayload(len);
			case ARRAY:
				int arraySize = unpacker.unpackArrayHeader();
				List<Object> list = new ArrayList<>(arraySize);
				for (int i = 0; i < arraySize; i++) {
					list.add(unpackDynamic(unpacker));
				}
				return list;
			case MAP:
				int mapSize = unpacker.unpackMapHeader();
				Map<String, Object> map = new LinkedHashMap<>(mapSize);
				for (int i = 0; i < mapSize; i++) {
					String key = unpacker.unpackString(); // Assuming string keys
					map.put(key, unpackDynamic(unpacker));
				}
				return map;
			default:
				unpacker.skipValue();
				return null;
		}
	}

	private final CompoundButton.OnCheckedChangeListener mOnCheckedChangeListener
			= new CompoundButton.OnCheckedChangeListener() {
		@Override
		public void onCheckedChanged(
				final CompoundButton compoundButton, final boolean isChecked) {

			if (compoundButton.getId() == R.id.camera_button) {
				new Thread(() -> {
					try (ZContext context = new ZContext()) {
						String ip = "192.168.178.78";
						String port = "50019";
						ZMQ.Socket remote_socket = context.createSocket(SocketType.REQ);
						remote_socket.connect("tcp://" + ip + ":" + port);

						remote_socket.send("SUB_PORT");
						String subPort = remote_socket.recvStr();
						Log.e(TAG, "SubPort:" + subPort);

						ZMQ.Socket subscriber = context.createSocket(SocketType.SUB);
						subscriber.connect("tcp://" + ip + ":" + subPort);
						subscriber.subscribe("frame.");
						subscriber.subscribe("pupil.");

						Mat srcMat = new Mat();

						while (!Thread.currentThread().isInterrupted()) {
							ZMsg msg = ZMsg.recvMsg(subscriber);

							if (msg != null) {
								// Pop frames as Strings or byte arrays (FIFO order)
								String topic = msg.popString();
								byte[] bPayload = msg.pop().getData();
								try (MessageUnpacker unpacker = MessagePack.newDefaultUnpacker(bPayload)) {

									Map<String, Object> payload = (Map<String, Object>)unpackDynamic(unpacker);
									//Log.e(TAG, "Payload: " + payload.toString());

									if (topic.startsWith("frame.")) {
										byte[] imageData = msg.pop().getData();

										Bitmap resultBitmap = BitmapFactory.decodeByteArray(imageData, 0, imageData.length);
										Utils.bitmapToMat(resultBitmap, srcMat);
									}
									else if (topic.startsWith("pupil.")) {
										if (!srcMat.empty()) {
											Map<String, Object> ellipse = (Map<String, Object>) payload.get("ellipse");
											List<Double> center = (List<Double>) ellipse.get("center");
											List<Double> axes = (List<Double>) ellipse.get("axes");
											Double angle = (Double) ellipse.get("angle");

											Imgproc.ellipse(srcMat,
													new Point(center.get(0), center.get(1)),
													new org.opencv.core.Size(axes.get(0), axes.get(1)),
													angle,
													0,
													360,
													new Scalar(255, 0, 255, 255)
											);

											Bitmap outputBitmap = Bitmap.createBitmap(
													srcMat.cols(),
													srcMat.rows(),
													Bitmap.Config.ARGB_8888
											);
											Utils.matToBitmap(srcMat, outputBitmap);

											runOnUiThread(() -> {
												imageView.setImageBitmap(outputBitmap);
											});
											//Log.e(TAG, center.toString() + ", " + axes.toString() + "," + angle);
										}
									}
								} catch (IOException e) {
									Log.e(TAG, "Exception: " + e);
								}
								msg.destroy();
							}
						}
						srcMat.release();
					}
				}).start();
			}
		}
	};

	@Override
	protected void onStart() {
		super.onStart();
		mUSBMonitor.register();

		executor.execute(() -> {
			if (!Python.isStarted()) {
				Python.start(new AndroidPlatform(this));
			}

			Python python = Python.getInstance();
			List<PyObject> sysargv = python.getModule("sys").get("argv").asList();
			sysargv.clear();
			sysargv.add(PyObject.fromJava("main.py"));
			sysargv.add(PyObject.fromJava("service"));

			pupilLabs_pythonModule = python.getModule("main"); // Points to process_image.py

			pupilLabs_pythonModule.callAttr("launch");

		});
	}

	@Override
	protected void onStop() {
		mUSBMonitor.unregister();
		super.onStop();
	}

	@Override
	protected void onDestroy() {
		if (mUSBMonitor != null) {
			mUSBMonitor.destroy();
			mUSBMonitor = null;
		}
		super.onDestroy();
	}

	private final OnDeviceConnectListener mOnDeviceConnectListener = new OnDeviceConnectListener() {
		@Override
		public void onAttach(final UsbDevice device) {
			Log.w(TAG, "onAttach:" + device);
			Toast.makeText(MainActivity.this, "USB_DEVICE_ATTACHED", Toast.LENGTH_SHORT).show();
		}

		@Override
		public void onConnect(final UsbDevice device, final UsbControlBlock ctrlBlock, final boolean createNew) {
			Log.w(TAG, "onConnect:" + device);
		}


		@Override
		public void onDisconnect(final UsbDevice device, final UsbControlBlock ctrlBlock) {
			Log.w(TAG, "onDisconnect:" + device);
		}

		@Override
		public void onDettach(final UsbDevice device) {
			if (DEBUG) Log.v(TAG, "onDettach:" + device);
			Toast.makeText(MainActivity.this, "USB_DEVICE_DETACHED", Toast.LENGTH_SHORT).show();
		}

		@Override
		public void onCancel(final UsbDevice device) {
			if (DEBUG) Log.v(TAG, "onCancel: " + device);
		}
	};

	/**
	 * to access from CameraDialog
	 * @return
	 */
	@Override
	public USBMonitor getUSBMonitor() {
		return mUSBMonitor;
	}

	@Override
	public void onDialogResult(boolean canceled) {
		if (canceled) {
			/*runOnUiThread(new Runnable() {
				@Override
				public void run() {
					setCameraButton();
				}
			}, 0);*/
		}
	}

}
