import { registerWebModule, NativeModule } from 'expo';

// CustomPcmPlayerModule is not available on the web platform.
class CustomPcmPlayerModule extends NativeModule<{}> {}

export default registerWebModule(CustomPcmPlayerModule, 'CustomPcmPlayerModule');
