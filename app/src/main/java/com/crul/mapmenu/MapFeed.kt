package com.crul.mapmenu

import rikka.shizuku.Shizuku

data class Ent(val alive: Boolean, val team: Int, val x: Float, val y: Float, val hp: Int, val dist: Float, val angle: Float, val visible: Boolean)

object MapFeed {
    private const val TARGET = "com.mobile.legends"
    private const val OFF_ENTITY_LIST = 0x0L
    private const val OFF_LOCAL_PLAYER = 0x0L
    private const val OFF_VIEW_MATRIX = 0x0L
    private const val OFF_CAMERA_YAW = 0x0L
    private const val OFF_POS = 0x30L
    private const val OFF_HP = 0x1A0L
    private const val OFF_TEAM = 0x1C0L
    private var cachedPid = -1

    fun pull(): List<Ent> {
        if (!Shizuku.pingBinder()) return emptyList()
        val pid = findPid() ?: return emptyList()
        val base = findLibBase(pid) ?: return emptyList()
        val localPtr = readU64(pid, base + OFF_LOCAL_PLAYER) ?: return emptyList()
        val entList = readU64(pid, base + OFF_ENTITY_LIST) ?: return emptyList()
        val vm = readBytes(pid, base + OFF_VIEW_MATRIX, 64)?.let { bytesToFloats(it, 16) } ?: return emptyList()
        val yaw = readFloat(pid, base + OFF_CAMERA_YAW) ?: 0f
        val selfPos = readBytes(pid, localPtr + OFF_POS, 12)?.let { bytesToFloats(it, 3) } ?: floatArrayOf(0f,0f,0f)
        val out = mutableListOf<Ent>()
        for (i in 0 until 32) {
            val e = readU64(pid, entList + i * 8L) ?: continue
            if (e == 0L) continue
            val pos = readBytes(pid, e + OFF_POS, 12)?.let { bytesToFloats(it, 3) } ?: continue
            val hp = readFloat(pid, e + OFF_HP) ?: continue
            val team = readInt(pid, e + OFF_TEAM) ?: -1
            if (hp <= 0f || team == 0) continue
            val vw = vm[3]*pos[0] + vm[7]*pos[1] + vm[11]*pos[2] + vm[15]
            var sx = 0f; var sy = 0f; var vis = false
            if (vw > 0.001f) {
                val nx = (vm[0]*pos[0] + vm[4]*pos[1] + vm[8]*pos[2] + vm[12]) / vw
                val ny = (vm[1]*pos[0] + vm[5]*pos[1] + vm[9]*pos[2] + vm[13]) / vw
                sx = (nx * 0.5f + 0.5f) * 1080f
                sy = (1f - (ny * 0.5f + 0.5f)) * 2400f
                vis = sx in 0f..1080f && sy in 0f..2400f
            }
            val dx = pos[0] - selfPos[0]; val dz = pos[2] - selfPos[2]
            var ang = Math.toDegrees(kotlin.math.atan2(dz.toDouble(), dx.toDouble())).toFloat() - yaw
            while (ang < 0f) ang += 360f
            while (ang >= 360f) ang -= 360f
            out.add(Ent(true, team, if (vis) sx else 0f, if (vis) sy else 0f, hp.toInt(), kotlin.math.hypot(dx, dz), ang, vis))
        }
        return out
    }

    private fun findPid(): Int? {
        if (cachedPid > 0) return cachedPid
        val res = exec("pidof $TARGET").trim()
        if (res.isEmpty()) return null
        cachedPid = res.split(" ").first().toIntOrNull()
        return cachedPid
    }
    private fun findLibBase(pid: Int): Long? {
        val maps = exec("cat /proc/$pid/maps | grep libgame.so | head -n 1")
        val dash = maps.indexOf('-')
        if (dash <= 0) return null
        return maps.substring(0, dash).toLongOrNull(16)
    }
    private fun exec(cmd: String): String {
        val m = Shizuku::class.java.getDeclaredMethod("newProcess", Array<String>::class.java, Array<String>::class.java, String::class.java)
        val p = m.invoke(null, arrayOf("sh", "-c", cmd), null, null) as Process
        val b = p.inputStream.readBytes(); p.waitFor()
        return String(b)
    }
    private fun readBytes(pid: Int, addr: Long, len: Int): ByteArray? {
        val o = exec("dd if=/proc/$pid/mem bs=1 skip=$addr count=$len 2>/dev/null | base64").replace("\n","").trim()
        if (o.isEmpty()) return null
        return android.util.Base64.decode(o, android.util.Base64.DEFAULT)
    }
    private fun bytesToFloats(b: ByteArray, n: Int): FloatArray {
        val bb = java.nio.ByteBuffer.wrap(b).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        return FloatArray(n) { bb.float }
    }
    private fun readFloat(pid: Int, addr: Long): Float? = readBytes(pid, addr, 4)?.let { bytesToFloats(it, 1)[0] }
    private fun readInt(pid: Int, addr: Long): Int? = readBytes(pid, addr, 4)?.let { java.nio.ByteBuffer.wrap(it).order(java.nio.ByteOrder.LITTLE_ENDIAN).int }
    private fun readU64(pid: Int, addr: Long): Long? = readBytes(pid, addr, 8)?.let { java.nio.ByteBuffer.wrap(it).order(java.nio.ByteOrder.LITTLE_ENDIAN).long }
}
