package net.kloet.voicechatint16fix.mixin;

import org.lwjgl.openal.AL11;
import org.lwjgl.openal.ALC11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "de.maxhenkel.voicechat.voice.client.microphone.ALMicrophone", remap = false)
public abstract class ALMicrophoneMixin {

	@Shadow
	private long device;
	@Shadow
	private int bufferSize;
	@Shadow
	private boolean captureStereo;

	@Shadow
	public abstract int available();

	@Redirect(method = {"openMic", "tryOpenMic"}, at = @At(value = "INVOKE", target = "Lorg/lwjgl/openal/ALC11;alcCaptureOpenDevice(Ljava/lang/CharSequence;III)J"), require = 0, remap = false)
	private long voicechatInt16Fix$openInt16(CharSequence name, int freq, int fmt, int size) {
		return ALC11.alcCaptureOpenDevice(name, freq, this.captureStereo ? AL11.AL_FORMAT_STEREO16 : AL11.AL_FORMAT_MONO16, size);
	}

	@Inject(method = "read", at = @At("HEAD"), cancellable = true, remap = false)
	private void voicechatInt16Fix$readInt16(CallbackInfoReturnable<short[]> cir) {
		int available = this.available();
		if (this.bufferSize > available) {
			throw new IllegalStateException(String.format("Failed to read from microphone: Capacity %s, available %s", this.bufferSize, available));
		}
		short[] buff = new short[this.captureStereo ? this.bufferSize * 2 : this.bufferSize];
		ALC11.alcCaptureSamples(this.device, buff, this.bufferSize);
		int err = ALC11.alcGetError(this.device);
		if (err != ALC11.ALC_NO_ERROR) {
			throw new IllegalStateException("OpenAL capture error: " + err);
		}
		if (this.captureStereo) {
			short[] mono = new short[this.bufferSize];
			for (int i = 0; i < this.bufferSize; i++) {
				mono[i] = (short) (((int) buff[i * 2] + (int) buff[i * 2 + 1]) / 2);
			}
			cir.setReturnValue(mono);
		} else {
			cir.setReturnValue(buff);
		}
	}
}
