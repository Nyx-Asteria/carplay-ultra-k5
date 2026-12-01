package ioniq6.cpclimate;

import android.os.Binder;
import android.os.IBinder;
import android.os.Parcel;

import java.util.List;
import java.util.Map;
import java.util.concurrent.LinkedBlockingQueue;

/**
 * M4: the car's climate on CarPlay, both ways. Once a second (while the phone is on a vehicle
 * state stream) it reads DATCService's voice-control status flags and the front seat heat
 * states via BCM feedback, adds the temperatures DATCService's callback reports, and hands the result
 * (ClimateMap) to the session's VehicleState, which tells the phone what changed. What the phone
 * writes comes back as phoneWrote and goes to the car, in order, on a thread of its own, as
 * the commands ClimateMap.commands chooses (the ones tested on the car on 2026-11-07).
 */
final class CarClimate extends Thread implements VehicleState.Car {
    static final String DATC = "com.hkmc.micom.datc", DATC_IFACE = "com.hkmc.datc.IDATCService";
    static final String LISTENER_IFACE = "com.hkmc.datc.IDATCListener";
    static final String USM = "com.hkmc.micom.usm", USM_IFACE = "com.hkmc.usm.IUSMService";
    /** DATCService listener call (valid because its fingerprint is checked before registering) */
    static final int ON_TEMPERATURES = 0x1;
    static final int F_FAN = 5, F_MODE = 6, F_AUTO = 8, F_AC = 9, F_DEFROST = 10, F_INTAKE = 11, F_ON = 12;
    static final int F_DRIVER_F = 2, F_PASSENGER_RAW = 29, F_SYNC = 22;
    static final long PERIOD_MS = 1000;
    /** the rear defroster: its state from BCMService's listener, set through VRService (1 on, 0 off; READY only) */
    static final String BCM = "com.hkmc.micom.bcm", BCM_IFACE = "com.hkmc.bcm.IBCMService";
    static final String BCM_LISTENER_IFACE = "com.hkmc.bcm.IBCMListener";
    static final String VR_SERVICE = "com.hkmc.vr", VR_IFACE = "com.hkmc.vr.IVRService";
    /** BCMService listener calls (valid because its fingerprint is checked before registering) */
    static final int BCM_LAST_CALL = 0x37;
    static final int ON_TELE_HEATING = 0x14, ON_DIGITAL_KEY_DATA = 0x25, ON_MODEM_INFO = 0x27;
    /** the rear_defrost setting (CpClimate) */
    static volatile boolean rearDefrost;

    /** the car's calls, looked up by name and signature in its framework (CarApi); -1: not on this firmware */
    static final int txRegisterDatc = CarApi.code(CarApi.DATC, "registerDATCListener", "(Lcom/hkmc/datc/IDATCListener;Landroid/os/IBinder;)V");
    static final int txUnit = CarApi.code(CarApi.DATC, "getTemperatureUnit", "()I");
    static final int txDriverOnly = CarApi.code(CarApi.DATC, "getDriverOnlyValue", "()I");
    static final int txGetStatus = CarApi.code(CarApi.DATC, "getVRClimateStatus", "(I)F");
    static final int txSetStatus = CarApi.code(CarApi.DATC, "setVRClimateStatus", "(III)V");
    static final int txSetFront = CarApi.code(CarApi.DATC, "setFrontClimateControl", "(II)V");
    static final int txDriverSeat = CarApi.code(CarApi.BCM, "getDrvSeatHeatState", "()I");
    static final int txPassengerSeat = CarApi.code(CarApi.BCM, "getAstSeatHeatState", "()I");
    static final int txSetDriverSeat = CarApi.code(CarApi.USM, "setFrontSeatHeatDrvStep", "(I)V");
    static final int txSetPassengerSeat = CarApi.code(CarApi.USM, "setFrontSeatHeatAstStep", "(I)V");
    static final int txRear = CarApi.code(CarApi.VR, "set_RrDefogger_Cmd_AVN", "(I)V");
    static final int txRegisterBcm = CarApi.code(CarApi.BCM, "registerBCMListener", "(Lcom/hkmc/bcm/IBCMListener;Landroid/os/IBinder;)V");
    /** the ambient light test: the mood light's red, green and blue (0-255) on USMService, set and read */
    static final int txAmbRed = CarApi.code(CarApi.USM, "setDualLight_BottomRed", "(I)V");
    static final int txAmbGreen = CarApi.code(CarApi.USM, "setDualLight_BottomGreen", "(I)V");
    static final int txAmbBlue = CarApi.code(CarApi.USM, "setDualLight_BottomBlue", "(I)V");
    static final int txGetAmbRed = CarApi.code(CarApi.USM, "getDualLight_BottomRed", "()I");
    static final int txGetAmbGreen = CarApi.code(CarApi.USM, "getDualLight_BottomGreen", "()I");
    static final int txGetAmbBlue = CarApi.code(CarApi.USM, "getDualLight_BottomBlue", "()I");
    /** the ambient_test setting (CpClimate) */
    static volatile boolean ambientTest;
    /** Legacy rear seat methods (not used on K5); front wheel uses explicit VRService control. */
    static final int txRearLeftSeat = CarApi.code(CarApi.USM, "getRearSeatHeat_LeftState", "()I");
    static final int txRearRightSeat = CarApi.code(CarApi.USM, "getRearSeatHeat_RightState", "()I");
    static final int txSetRearLeft = CarApi.code(CarApi.USM, "setRearSeatHeatLeftStep", "(I)V");
    static final int txSetRearRight = CarApi.code(CarApi.USM, "setRearSeatHeatRightStep", "(I)V");
    static final int txSetWheel = CarApi.code(CarApi.VR, "set_StrgWhlHeated_Cmd_AVN", "(I)V");
    /** the listeners are answered by hand, so only when they are exactly the ones this was written for */
    static final boolean datcListenerOk = CarApi.DATC_LISTENER_PRINT.equals(CarApi.fingerprint(CarApi.DATC_LISTENER));
    static final boolean bcmListenerOk = CarApi.BCM_LISTENER_PRINT.equals(CarApi.fingerprint(CarApi.BCM_LISTENER));

    final VehicleState[] state;
    final VsChannel[] lanes;
    final VsChannel.Log out;
    private IBinder datc;
    private Temperatures temps;
    private final SeatCommandTrace seatTrace = new SeatCommandTrace();
    private final PassengerTempTrace passengerTrace = new PassengerTempTrace();
    private int failures;
    private volatile UnitObservation unitObservation;
    static final class UnitObservation {
        final VsChannel.Epoch owner;
        final int unit;
        final long at;
        UnitObservation(VsChannel.Epoch owner,int unit,long at){this.owner=owner;this.unit=unit;this.at=at;}
        int forOwner(VsChannel.Epoch requested,long now){
            return requested==owner&&VsChannel.epochCurrent(owner)&&now>=at&&now-at<=3000
                &&(unit==ClimateMap.CELSIUS||unit==ClimateMap.FAHRENHEIT)?unit:-1;
        }
    }
    private final SessionCommandQueue<ClimateMap.Command> commands = new SessionCommandQueue<ClimateMap.Command>(32,64);
    private Body body;
    private IBinder bcm;
    private boolean bodyTried;
    private long lastBodyAttempt;

    /**
     * BCMService's listener, answered exactly as the stock com.hkmc.bcm.IBCMListener.Stub (automotive.jar,
     * CEEV 260507) does: 55 calls (1-0x37), all plain reads and writeNoException, except onDigitalKeyDataChanged
     * (0x25) and onModemInfoChanged (0x27), whose byte[] is an out parameter: the length is read and an array of
     * that length must go back, or system_server's proxy throws "bad array lengths" and the unit reboots (what
     * HMG-API's vehicle listener did, see the boot loop of 2026-11-07). Nothing here may throw back into
     * system_server. onRemoteTeleHeatingStatusChanged (0x14) is (mStWheelHeatState, mDefoggerState), sent on
     * every change and once at registration.
     */
    static final class Body extends Binder {
        volatile int defogger = -1, wheel = -1;
        final Binder token=new Binder();

        @Override
        protected boolean onTransact(int code, Parcel data, Parcel reply, int flags) {
            if (code == INTERFACE_TRANSACTION) {
                if (reply != null) reply.writeString(BCM_LISTENER_IFACE);
                return true;
            }
            if (code < FIRST_CALL_TRANSACTION || code > BCM_LAST_CALL) return false;
            boolean array = code == ON_DIGITAL_KEY_DATA || code == ON_MODEM_INFO;
            byte[] back = null;
            try {
                data.enforceInterface(BCM_LISTENER_IFACE);
                if (array) {
                    int n = data.readInt();
                    back = n < 0 || n > 65536 ? null : new byte[n];
                } else if (code == ON_TELE_HEATING && data.dataAvail()>=8) {
                    int w = data.readInt();
                    int d = data.readInt();
                    wheel = w;
                    defogger = d;
                }
            } catch (Throwable t) {
                // a call we can't read: answer it all the same
            }
            if (reply != null) {
                reply.writeNoException();
                if (array) reply.writeByteArray(back);
            }
            return true;
        }
    }

    /** DATCService's temperature callback (synchronous: every call is answered at once) */
    static final class Temperatures extends Binder {
        volatile ClimateMap.TemperatureSample sample;
        final Binder token = new Binder();

        @Override
        protected boolean onTransact(int code, Parcel data, Parcel reply, int flags) {
            if (code == INTERFACE_TRANSACTION) {
                if (reply != null) reply.writeString(LISTENER_IFACE);
                return true;
            }
            try {
                if (code == ON_TEMPERATURES) {
                    data.enforceInterface(LISTENER_IFACE);
                    if(data.dataAvail()<28){if(reply!=null)reply.writeNoException();return true;}
                    float dc = data.readFloat();
                    int ds = data.readInt();
                    data.readFloat();
                    data.readInt();
                    float pc = data.readFloat();
                    int ps = data.readInt();
                    float pf = data.readFloat();
                    sample = new ClimateMap.TemperatureSample(dc,ds,pc,pf,ps,
                            android.os.SystemClock.elapsedRealtime());
                }
            } catch (Throwable t) {
                // a callback we can't read: keep the last values
            }
            if (reply != null) reply.writeNoException();
            return true;
        }
    }

    CarClimate(VehicleState[] state, VsChannel[] lanes, VsChannel.Log out) {
        super("cp-climate-car");
        this.state = state;
        this.lanes = lanes;
        this.out = out;
        setDaemon(true);
    }

    @Override
    public void phoneWrote(VehicleState owner, Map<Long, Object> written, Map<Long, Object> now) {
        if (!SessionCommandQueue.current(owner, state)) return;
        UnitObservation observation=unitObservation;
        int requestedUnit=observation==null?-1:observation.forOwner(owner.connectionEpoch,android.os.SystemClock.elapsedRealtime());
        if ((written.containsKey(ClimateMap.DRIVER_TARGET) || written.containsKey(ClimateMap.PASSENGER_TARGET))
                && requestedUnit!=ClimateMap.CELSIUS && requestedUnit!=ClimateMap.FAHRENHEIT)
            out.log("[climate-command] temperature withheld: OEM unit unavailable");
        List<ClimateMap.Command> list = ClimateMap.commands(written, now, requestedUnit);
        for (Map.Entry<Long,Object> e : written.entrySet()) {
            long iid = e.getKey();
            if (iid == ClimateMap.DRIVER_SEAT_LEVEL || iid == ClimateMap.DRIVER_SEAT_ON
                    || iid == ClimateMap.PASSENGER_SEAT_LEVEL || iid == ClimateMap.PASSENGER_SEAT_ON
                    || iid == ClimateMap.DRIVER_VENT_LEVEL || iid == ClimateMap.DRIVER_VENT_ON
                    || iid == ClimateMap.PASSENGER_VENT_LEVEL || iid == ClimateMap.PASSENGER_VENT_ON)
                out.log("[seat] write iid=" + iid + " value=" + e.getValue() + " commands=" + list);
        }
        if (!rearDefrost) {
            for (java.util.Iterator<ClimateMap.Command> i = list.iterator(); i.hasNext(); )
                if (i.next().kind == ClimateMap.REAR) i.remove();
        }
        // the ambient light test setting: a #RRGGBB, sent to the car only while the ambient_test setting is on
        Object ambient = written.get(VehicleState.AMBIENT_VALUE);
        if (ambient != null) {
            int[] rgb = parseColor(ambient);
            if (rgb == null) out.log("AMBIENT ignored: " + ambient + " is not #RRGGBB");
            else if (!ambientTest) out.log("AMBIENT test is off, not sending " + ambient);
            else list.add(new ClimateMap.Command(ClimateMap.AMBIENT, rgb[0], rgb[1], rgb[2]));
        }
        if (list.isEmpty() && ambient == null) out.log("CAR nothing to send for " + written.keySet());
        for (java.util.Iterator<ClimateMap.Command> it=list.iterator(); it.hasNext();) {
            ClimateMap.Command command=it.next();
            if (!allowed(command)) { out.log("CAR test switch withheld " + command); it.remove(); }
        }
        if (!list.isEmpty() && !commands.offer(owner,state,list))
            out.log("[climate] command batch withheld: stale owner or queue capacity");
    }

    /** sends the queued commands, one at a time */
    void startSender() {
        Thread t = new Thread("cp-climate-car-send") {
            @Override
            public void run() {
                while (true) {
                    SessionCommandQueue.Batch<ClimateMap.Command> batch;
                    try { batch=commands.take(); }
                    catch (InterruptedException e) { return; }
                    for (ClimateMap.Command command : batch.commands) {
                        if (!SessionCommandQueue.current(batch.owner,state)) {
                            out.log("[climate] discarded finalized session's pending commands");
                            break;
                        }
                        try {
                            long generation=batch.owner.connectionEpoch.generation;
                            long dispatched=android.os.SystemClock.elapsedRealtime();
                            int side=command.a==ClimateMap.SET_DRIVER_SEAT ? 0 : 1;
                            int before=side==0 ? lastDriverRaw : lastPassengerRaw;
                            if (send(command,batch.owner)) {
                                out.log("CAR sent " + command);
                                if (SessionCommandQueue.current(batch.owner,state)) {
                                    if (command.kind==ClimateMap.SEAT)
                                        out.log(seatTrace.accepted(side,command.b,before,generation,android.os.SystemClock.elapsedRealtime()));
                                    if (command.kind==ClimateMap.FRONT && (command.a==ClimateMap.FRONT_PASSENGER_C || command.a==ClimateMap.FRONT_PASSENGER_F))
                                        out.log(passengerTrace.accepted(command.a==ClimateMap.FRONT_PASSENGER_C,command.b,generation,dispatched));
                                }
                            }
                        } catch (Throwable t) {
                            out.log("CAR " + command + " failed: " + t);
                        }
                    }
                }
            }
        };
        t.setDaemon(true);
        t.start();
    }

    private static volatile hmgapi.hook.ModContext testContext;

    static void configureTestSwitches(hmgapi.hook.ModContext context) {
        testContext = context;
    }

    static boolean allowed(ClimateMap.Command c) {
        hmgapi.hook.ModContext m = testContext;
        if (m == null || !m.enabled() || !m.settingBoolean("k5_integration", true)) return false;
        if (c.kind == ClimateMap.REAR) return rearDefrost;
        if (c.kind == ClimateMap.WHEEL) return VehicleState.wheelHeater && wheelAvailable() && (c.a == 0 || c.a == 1);
        if (c.kind == ClimateMap.SEAT)
            return (c.a == ClimateMap.SET_DRIVER_SEAT || c.a == ClimateMap.SET_PASSENGER_SEAT)
                    && c.b >= 2 && c.b <= 8;
        if (c.kind == ClimateMap.VR)
            return c.a == 2 || c.a == 5 || c.a == 6 || c.a == 8 || c.a == 9 || c.a == 10 || c.a == 11 || c.a == 22;
        if (c.kind == ClimateMap.FRONT)
            return c.a == ClimateMap.FRONT_DRIVER_C || c.a == ClimateMap.FRONT_PASSENGER_C || c.a == ClimateMap.FRONT_PASSENGER_F;
        return false;
    }

    /** sends a command; false if nothing needed sending */
    boolean send(ClimateMap.Command c,VehicleState owner) throws Exception {
        if (!allowed(c)||!SessionCommandQueue.current(owner,state)) { out.log("CAR test switch withheld " + c); return false; }
        if (c.kind == ClimateMap.REAR) return pressRear(c.a,owner);
        if (c.kind == ClimateMap.AMBIENT) return writeAmbient(c.a, c.b, c.c);
        if (c.kind == ClimateMap.WHEEL) return setWheel(c.a == 1,owner);
        int code = c.kind == ClimateMap.SEAT
                ? (c.a == ClimateMap.SET_DRIVER_SEAT ? txSetDriverSeat : c.a == ClimateMap.SET_PASSENGER_SEAT ? txSetPassengerSeat
                : c.a == ClimateMap.SET_REAR_LEFT ? txSetRearLeft : c.a == ClimateMap.SET_REAR_RIGHT ? txSetRearRight : -1)
                : c.kind == ClimateMap.VR ? txSetStatus : txSetFront;
        if (code < 0) throw new IllegalStateException("this firmware has no such call");
        IBinder b = service(c.kind == ClimateMap.SEAT ? USM : DATC);
        if (b == null || !(c.kind==ClimateMap.SEAT?USM_IFACE:DATC_IFACE).equals(b.getInterfaceDescriptor()))
            throw new IllegalStateException("vehicle service unavailable or descriptor mismatch");
        if (ClimateMap.commandTemperatureUnit(c)!=0
                && !ClimateMap.temperatureUnitMatches(c,temperatureUnit(b))) {
            out.log("[climate-command] temperature withheld: OEM unit changed or unavailable");
            return false;
        }
        if (!SessionCommandQueue.current(owner,state)) return false;
        Parcel data = Parcel.obtain(), reply = Parcel.obtain();
        try {
            data.writeInterfaceToken(c.kind == ClimateMap.SEAT ? USM_IFACE : DATC_IFACE);
            if (c.kind == ClimateMap.SEAT) {
                data.writeInt(c.b);
            } else {
                data.writeInt(c.a);
                data.writeInt(c.b);
                if (c.kind == ClimateMap.VR) data.writeInt(c.c);
            }
            if(!allowed(c)||!SessionCommandQueue.current(owner,state))return false;
            if (!b.transact(code, data, reply, 0)) throw new IllegalStateException("vehicle transaction rejected");
            reply.readException();
        } finally {
            data.recycle();
            reply.recycle();
        }
        return true;
    }

    /**
     * the car's rear defroster: VRService set_RrDefogger_Cmd_AVN puts its value straight on the CAN signal
     * C_RrDefoggerCmdAVN, 1 on and 0 off (what the stock voice handler sends; tested 2026-11-08: 0 turned it off in
     * 90 ms). Not a toggle, so it is safe to send whatever the car's state; READY only.
     */
    boolean pressRear(int want,VehicleState owner) throws Exception {
        if (txRear < 0) throw new IllegalStateException("this firmware has no set_RrDefogger_Cmd_AVN(int)");
        IBinder vr = service(VR_SERVICE);
        if (vr == null) throw new IllegalStateException("no " + VR_SERVICE);
        Parcel data = Parcel.obtain(), reply = Parcel.obtain();
        try {
            data.writeInterfaceToken(VR_IFACE);
            data.writeInt(want == 1 ? 1 : 0);
            if(!SessionCommandQueue.current(owner,state)||!VR_IFACE.equals(vr.getInterfaceDescriptor()))return false;
            if(!vr.transact(txRear, data, reply, 0))throw new IllegalStateException("rear transaction rejected");
            reply.readException();
        } finally {
            data.recycle();
            reply.recycle();
        }
        return true;
    }

    /** registers the BCMService listener once (only with the rear_defrost setting on) */
    void watchBody() {
        if (bcm != null && bcm.isBinderAlive()) return;
        if (bodyTried && !bcmListenerOk) return;
        if (bodyTried && android.os.SystemClock.elapsedRealtime() - lastBodyAttempt < 5000) return;
        bodyTried = true;
        lastBodyAttempt = android.os.SystemClock.elapsedRealtime();
        bcm = null;
        body=null;
        if (!bcmListenerOk || txRegisterBcm < 0) {
            out.log("CAR body listener left out: " + (bcmListenerOk ? "no registerBCMListener" : "IBCMListener differs from the one cp-climate answers")
                    + "; the rear window button still works, without the car's state");
            return;
        }
        Parcel data = Parcel.obtain(), reply = Parcel.obtain();
        try {
            IBinder b = service(BCM);
            if (b == null || !BCM_IFACE.equals(b.getInterfaceDescriptor())) throw new IllegalStateException("BCM unavailable");
            Body listener=new Body();
            data.writeInterfaceToken(BCM_IFACE);
            data.writeStrongBinder(listener);
            data.writeStrongBinder(listener.token);
            if (!b.transact(txRegisterBcm, data, reply, 0)) throw new IllegalStateException("BCM listener registration rejected");
            reply.readException();
            bcm = b;
            body=listener;
            out.log("CAR body listener registered, rear defroster " + body.defogger);
        } catch (Throwable t) {
            out.log("CAR body listener not registered: " + t);
        } finally {
            data.recycle();
            reply.recycle();
        }
    }

    @Override
    public void run() {
        out.log("CAR reader and sender started; " + calls());
        startSender();
        String last = null;
        while (true) {
            try {
                Thread.sleep(PERIOD_MS);
                VehicleState vs;
                synchronized (state) { vs = state[0]; }
                if (vs == null || !(lanes[0].isOpen() || lanes[1].isOpen())) continue;
                long readStarted=android.os.SystemClock.elapsedRealtime();
                ClimateMap.Reading r = read();
                if (r == null || !SessionCommandQueue.current(vs,state)) continue;
                long generation=vs.connectionEpoch.generation;
                long now=android.os.SystemClock.elapsedRealtime();
                unitObservation=new UnitObservation(vs.connectionEpoch,r.unit,readStarted);
                logSeatObservation(seatTrace.observeSample(0,r.driverSeat,generation,readStarted,now));
                logSeatObservation(seatTrace.observeSample(1,r.passengerSeat,generation,readStarted,now));
                String temperatureResult=passengerTrace.observe(r.temperatureSample==null?null:r.temperatureSample.passenger,
                        r.passengerRaw,r.unit,r.sync,generation,now);
                if (temperatureResult!=null) out.log(temperatureResult);
                Map<Long, Object> values = ClimateMap.toCarPlay(r);
                String seen = values.toString();
                if (!seen.equals(last)) {
                    out.log("CAR " + describe(r));
                    last = seen;
                }
                if (VsChannel.epochCurrent(vs.connectionEpoch))
                    lanes[1].deliverOwned(vs,vs.fromCar(values));
                failures = 0;
            } catch (Throwable t) {
                datc = null;
                temps=null;
                unitObservation=null;
                if (failures++ < 5) out.log("CAR read failed: " + t);
            }
        }
    }

    /** which of the car's calls this firmware has, and whether they are the Ioniq 6's (CEEV 260507) numbers */
    static String calls() {
        int[] got = { txRegisterDatc, txUnit, txDriverOnly, txGetStatus, txSetStatus, txSetFront,
                txDriverSeat, txPassengerSeat, txSetDriverSeat, txSetPassengerSeat, txRear, txRegisterBcm };
        int[] ioniq6 = { 0x1, 0x3, 0x27, 0x29, 0x28, 0x41, 0x247, 0x248, 0xd5, 0xd6, 0xf, 0x1 };
        StringBuilder s = new StringBuilder("car calls");
        boolean same = true;
        for (int i = 0; i < got.length; i++) {
            s.append(i == 0 ? " " : ",").append(got[i] < 0 ? "missing" : Integer.toHexString(got[i]));
            same &= got[i] == ioniq6[i];
        }
        return s.append(same ? " (as the Ioniq 6's)" : " (NOT the Ioniq 6's numbers)")
                .append("; DATC listener ").append(datcListenerOk ? "verified" : "differs, not registered")
                .append(", BCM listener ").append(bcmListenerOk ? "verified" : "differs, not registered").toString();
    }

    private volatile int lastDriverRaw = Integer.MIN_VALUE, lastPassengerRaw = Integer.MIN_VALUE;

    private void logSeatObservation(SeatCommandTrace.Observation observation) {
        if (observation!=null) out.log(observation.text);
        // Do not issue speculative retries or extra hardware writes on timeout.
    }

    ClimateMap.Reading read() throws Exception {
        if (txGetStatus < 0) return null;   // no climate status call on this firmware: nothing to show
        if (datc == null || !datc.isBinderAlive()) {
            temps = null;
            unitObservation=null;
            datc = service(DATC);
            if (datc == null || !DATC_IFACE.equals(datc.getInterfaceDescriptor())){datc=null;return null;}
            if (datcListenerOk && txRegisterDatc >= 0) register(datc);
        }
        ClimateMap.Reading r = new ClimateMap.Reading();
        int initialUnit=temperatureUnit();
        r.on = status(F_ON);
        r.auto = status(F_AUTO);
        r.ac = status(F_AC);
        r.defrost = status(F_DEFROST);
        r.intake = status(F_INTAKE);
        r.fan = status(F_FAN);
        r.mode = status(F_MODE);
        r.driverF = status(F_DRIVER_F);
        r.passengerRaw = status(F_PASSENGER_RAW);
        r.sync = status(F_SYNC);
        int finalUnit=temperatureUnit();
        r.unit=initialUnit==finalUnit?finalUnit:-1;
        r.driverOnly = driverOnly();
        r.applyTemperatureSample(temps==null?null:temps.sample);
        // Same OEM feedback path as HMG-API Hub/Comfort: BCM, not USM.
        IBinder seatBody = service(BCM);
        if (seatBody != null) {
            int driverRaw = bodyInt(seatBody, txDriverSeat);
            int passengerRaw = bodyInt(seatBody, txPassengerSeat);
            if (driverRaw != lastDriverRaw || passengerRaw != lastPassengerRaw) {
                out.log("[seat] BCM raw driver=" + driverRaw + " passenger=" + passengerRaw);
                lastDriverRaw = driverRaw;
                lastPassengerRaw = passengerRaw;
            }
            r.driverSeat = validSeatState(driverRaw);
            r.passengerSeat = validSeatState(passengerRaw);
        }
        if (rearDefrost || VehicleState.wheelHeater) {
            watchBody();
            Body current=body;
            if(current!=null){
                if(rearDefrost&&(current.defogger==0||current.defogger==1))r.rearDefog=current.defogger;
                if(VehicleState.wheelHeater&&(current.wheel==0||current.wheel==1))r.wheel=current.wheel;
            }
        }
        return r;
    }

    void register(IBinder b) {
        Temperatures listener=new Temperatures();
        Parcel data = Parcel.obtain(), reply = Parcel.obtain();
        try {
            data.writeInterfaceToken(DATC_IFACE);
            data.writeStrongBinder(listener);
            data.writeStrongBinder(listener.token);
            if (!b.transact(txRegisterDatc, data, reply, 0)) throw new IllegalStateException("DATC listener registration rejected");
            reply.readException();
            temps=listener;
            out.log("CAR temperature listener registered");
        } catch (Throwable t) {
            out.log("CAR temperature listener not registered: " + t);
        } finally {
            data.recycle();
            reply.recycle();
        }
    }

    int driverOnly() {
        if (txDriverOnly < 0) return -1;
        Parcel data = Parcel.obtain(), reply = Parcel.obtain();
        try {
            data.writeInterfaceToken(DATC_IFACE);
            if (!datc.transact(txDriverOnly, data, reply, 0)) return -1;
            reply.readException();
            return reply.dataAvail()>=4 ? reply.readInt() : -1;
        } catch (Throwable t) {
            return -1;
        } finally {
            data.recycle();
            reply.recycle();
        }
    }

    int temperatureUnit() throws Exception {
        return temperatureUnit(datc);
    }

    int temperatureUnit(IBinder service) throws Exception {
        if (txUnit < 0 || service == null) return -1;
        Parcel data = Parcel.obtain(), reply = Parcel.obtain();
        try {
            data.writeInterfaceToken(DATC_IFACE);
            if (!service.transact(txUnit, data, reply, 0)) return -1;
            reply.readException();
            if (reply.dataAvail()<4) return -1;
            int actual=reply.readInt();
            return actual==ClimateMap.CELSIUS || actual==ClimateMap.FAHRENHEIT ? actual : -1;
        } finally {
            data.recycle();
            reply.recycle();
        }
    }

    float status(int flag) throws Exception {
        Parcel data = Parcel.obtain(), reply = Parcel.obtain();
        try {
            data.writeInterfaceToken(DATC_IFACE);
            data.writeInt(flag);
            if (!datc.transact(txGetStatus, data, reply, 0)) throw new IllegalStateException("DATC status rejected");
            reply.readException();
            if (reply.dataAvail()<4) throw new IllegalStateException("DATC status missing");
            return reply.readFloat();
        } finally {
            data.recycle();
            reply.recycle();
        }
    }

    /**
     * The ambient light test: the mood light's red, green and blue (USMService setDualLight_BottomRed, Green and
     * Blue, 0-255 as the car reports them: 2026-11-09 it read 255, 3, 10), then the car's own values read back
     * into the log, so a write the light ignored shows. Only the colour; mode and speed are left as they are.
     */
    boolean writeAmbient(int r, int g, int b) throws Exception {
        if (txAmbRed < 0 || txAmbGreen < 0 || txAmbBlue < 0)
            throw new IllegalStateException("this firmware has no setDualLight_Bottom* calls");
        IBinder usm = service(USM);
        if (usm == null) throw new IllegalStateException("no " + USM);
        int[] values = { clamp(r), clamp(g), clamp(b) };
        int[] codes = { txAmbRed, txAmbGreen, txAmbBlue };
        for (int k = 0; k < 3; k++) {
            Parcel data = Parcel.obtain(), reply = Parcel.obtain();
            try {
                data.writeInterfaceToken(USM_IFACE);
                data.writeInt(values[k]);
                usm.transact(codes[k], data, reply, 0);
                reply.readException();
            } finally {
                data.recycle();
                reply.recycle();
            }
        }
        out.log("AMBIENT wrote " + String.format("#%02X%02X%02X", values[0], values[1], values[2])
                + "; the car now reports " + ambientHex());
        return true;
    }

    /** HMG-API's explicit VRService wheel command and verified BCM callback feedback. */
    static boolean wheelAvailable() { return txSetWheel >= 0 && bcmListenerOk && txRegisterBcm >= 0; }

    static int validSeatState(int raw) { return raw >= 2 && raw <= 8 ? raw : -1; }

    static int bodyInt(IBinder b, int code) {
        if (code < 0) return -1;
        Parcel data = Parcel.obtain(), reply = Parcel.obtain();
        try {
            if(!BCM_IFACE.equals(b.getInterfaceDescriptor()))return -1;
            data.writeInterfaceToken(BCM_IFACE);
            if (!b.transact(code, data, reply, 0)) return -1;
            reply.readException();
            return reply.dataAvail()>=4 ? reply.readInt() : -1;
        } catch (Throwable t) {
            return -1;
        } finally {
            data.recycle();
            reply.recycle();
        }
    }

    boolean setWheel(boolean want,VehicleState owner) throws Exception {
        if (!wheelAvailable()) throw new IllegalStateException("wheel command or verified feedback unavailable");
        IBinder vr = service(VR_SERVICE);
        if (vr == null) throw new IllegalStateException("no " + VR_SERVICE);
        Parcel data = Parcel.obtain(), reply = Parcel.obtain();
        try {
            data.writeInterfaceToken(VR_IFACE);
            data.writeInt(want ? 1 : 0);
            if(!VR_IFACE.equals(vr.getInterfaceDescriptor())||!SessionCommandQueue.current(owner,state))return false;
            if (!vr.transact(txSetWheel, data, reply, 0)) throw new IllegalStateException("wheel transaction rejected");
            reply.readException();
        } finally {
            data.recycle();
            reply.recycle();
        }
        return true;
    }

    static int clamp(int v) {
        return v < 0 ? 0 : v > 255 ? 255 : v;
    }

    /** the car's mood light colour as #RRGGBB, or null if it can't be read */
    static String ambientHex() {
        try {
            IBinder usm = service(USM);
            if (usm == null) return null;
            int r = seat(usm, txGetAmbRed), g = seat(usm, txGetAmbGreen), b = seat(usm, txGetAmbBlue);
            if (r < 0 || r > 255 || g < 0 || g > 255 || b < 0 || b > 255) return null;
            return String.format("#%02X%02X%02X", r, g, b);
        } catch (Throwable t) {
            return null;
        }
    }

    /** "#RRGGBB" (or "RRGGBB") as {r, g, b}, or null */
    static int[] parseColor(Object o) {
        if (!(o instanceof String)) return null;
        String s = ((String) o).trim();
        if (s.startsWith("#")) s = s.substring(1);
        if (s.length() != 6) return null;
        try {
            int v = Integer.parseInt(s, 16);
            return new int[] { (v >> 16) & 255, (v >> 8) & 255, v & 255 };
        } catch (NumberFormatException e) {
            return null;
        }
    }

    static int seat(IBinder usm, int code) {
        if (code < 0) return -1;
        Parcel data = Parcel.obtain(), reply = Parcel.obtain();
        try {
            data.writeInterfaceToken(USM_IFACE);
            usm.transact(code, data, reply, 0);
            reply.readException();
            return reply.readInt();
        } catch (Throwable t) {
            return -1;
        } finally {
            data.recycle();
            reply.recycle();
        }
    }

    static IBinder service(String name) throws Exception {
        return (IBinder) Class.forName("android.os.ServiceManager").getMethod("getService", String.class).invoke(null, name);
    }

    static String describe(ClimateMap.Reading r) {
        return "on " + (int) r.on + " auto " + (int) r.auto + " ac " + (int) r.ac + " defrost " + (int) r.defrost
                + " intake " + (int) r.intake + " sync " + (int) r.sync + " driverOnly " + r.driverOnly + " unit " + r.unit + " fan " + (int) r.fan + " mode " + (int) r.mode + " driver " + r.driverF
                + "F/" + r.driverC + "C (" + Integer.toHexString(r.driverState) + ") passenger raw " + r.passengerRaw + " "
                + r.passengerC + "C/" + r.passengerF + "F (" + Integer.toHexString(r.passengerState) + ") seats " + r.driverSeat + "/" + r.passengerSeat
                + " rear defroster " + r.rearDefog;
    }
}
