package com.huihongcloud.visbot;

import android.os.Bundle;
import android.content.ComponentName;
import android.content.Intent;
import android.content.ActivityNotFoundException;
import android.util.Log;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

public class MainActivity extends AppCompatActivity {

    private static final float HEAD_MIN_ANGLE = -15.0f;
    private static final float HEAD_MAX_ANGLE = 15.0f;
    private static final float HEAD_ANGLE_STEP = 0.25f;

    private Button moveForward;
    private Button moveBackward;
    private Button turnLeft;
    private Button turnRight;
    private EditText headAngleInput;
    private Button setHeadAngle;
    private Button openSystemSettings;
    private UdpCommandServer udpCommandServer;
    private Thread controllerThread;
    private volatile boolean controllerRunning;

    boolean movingForward = false;
    boolean movingBackward = false;

    boolean turning = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        udpCommandServer = new UdpCommandServer(this);
        udpCommandServer.start();
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });
        moveForward = findViewById(R.id.move_forward);
        moveForward.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                NavigationUtil.sendMoveBroadcast(MainActivity.this, 1.0f, 1.0f);
            }
        });

        moveBackward = findViewById(R.id.move_backward);
        moveBackward.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                NavigationUtil.sendMoveBroadcast(MainActivity.this, -1.0f, 1.0f);
            }
        });

        turnLeft = findViewById(R.id.turn_left);
        turnLeft.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                NavigationUtil.sendRotateBroadcast(MainActivity.this, (float) (Math.toRadians(90)));
            }
        });

        turnRight = findViewById(R.id.turn_right);
        turnRight.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                NavigationUtil.sendRotateBroadcast(MainActivity.this, (float) (Math.toRadians(-90)));

            }
        });

        headAngleInput = findViewById(R.id.head_angle);
        setHeadAngle = findViewById(R.id.set_head_angle);
        setHeadAngle.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                String value = headAngleInput.getText().toString().trim();
                if (value.isEmpty()) {
                    headAngleInput.setError("请输入角度");
                    return;
                }
                try {
                    NavigationUtil.sendHeadAngleBroadcast(
                            MainActivity.this, Float.parseFloat(value));
                } catch (NumberFormatException e) {
                    headAngleInput.setError("请输入有效角度");
                }
            }
        });

        openSystemSettings = findViewById(R.id.open_system_settings);
        openSystemSettings.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                try {
                    Intent intent = new Intent();
                    intent.setComponent(new ComponentName(
                            "com.android.settings", "com.android.settings.Settings"));
                    startActivity(intent);
                } catch (ActivityNotFoundException e) {
                    Toast.makeText(MainActivity.this, "找不到系统设置", Toast.LENGTH_SHORT).show();
                }
            }
        });


        controllerRunning = true;
        controllerThread = new Thread(new Runnable() {
            @Override
            public void run() {
                boolean stopSent = true;
                while (controllerRunning) {
                    if (rt > 0.2) {
                        stopSent = false;
                        if (!movingForward) {
                            lastSendTimeStamp = System.currentTimeMillis();
                            NavigationUtil.sendMoveBroadcast(MainActivity.this, 5.0f, 100.0f);
                            movingForward = true;
                        }
                    } else if (lt > 0.2) {
                        stopSent = false;
                        if (!movingBackward) {
                            lastSendTimeStamp = System.currentTimeMillis();
                            NavigationUtil.sendMoveBroadcast(MainActivity.this, -5.0f, 100.0f);
                            movingBackward = true;
                        }
                    } else if (Math.abs(x) > 0.2) {
                        stopSent = false;
                        if (!turning) {
                            turning = true;
                            int flag = 1;
                            if (x < 0) {
                                flag = -1;
                            }
                            NavigationUtil.sendRotateBroadcast(MainActivity.this, 720f * flag);
                        }
                    } else {
                        movingForward = false;
                        movingBackward = false;
                        turning = false;
                        if (!stopSent) {
                            lastSendTimeStamp = System.currentTimeMillis();
                            NavigationUtil.sendMoveBroadcast(MainActivity.this, 0.0f, 0.0f);
                            stopSent = true;
                        }
                    }
                    updateHeadAngle();
                    try {
                        Thread.sleep(50);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                }
            }
        }, "controller-thread");
        controllerThread.start();


    }

    @Override
    protected void onDestroy() {
        controllerRunning = false;
        if (controllerThread != null) {
            controllerThread.interrupt();
            controllerThread = null;
        }
        if (udpCommandServer != null) {
            udpCommandServer.stop();
        }
        super.onDestroy();
    }

    private void updateHeadAngle() {
        final float deadZone = 0.15f;
        if (Math.abs(rightStickY) <= deadZone) {
            return;
        }

        headAngle -= rightStickY * HEAD_ANGLE_STEP;
        headAngle = Math.max(HEAD_MIN_ANGLE, Math.min(HEAD_MAX_ANGLE, headAngle));

        if (Math.abs(headAngle - lastSentHeadAngle) >= 2.0f) {
            NavigationUtil.sendHeadAngleBroadcast(MainActivity.this, headAngle);
            lastSentHeadAngle = headAngle;
        }
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        switch (keyCode) {
            case KeyEvent.KEYCODE_BUTTON_A:
                // A 键被按下
                return true;
            case KeyEvent.KEYCODE_BUTTON_B:
                return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    private long lastSendTimeStamp;

    private float lt;
    private float rt;

    private float x;
    private float rightStickY;
    private float headAngle;
    private float lastSentHeadAngle;

    @Override
    public boolean onGenericMotionEvent(MotionEvent event) {

        if ((event.getSource() & InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK &&
                event.getAction() == MotionEvent.ACTION_MOVE) {

            lt = event.getAxisValue(MotionEvent.AXIS_BRAKE); // 左扳机
            rt = event.getAxisValue(MotionEvent.AXIS_GAS); // 右扳机

            x = event.getAxisValue(MotionEvent.AXIS_X);

            rightStickY = event.getAxisValue(MotionEvent.AXIS_RZ);

            return true;
        }
        return super.onGenericMotionEvent(event);
    }
}
