import 'react-native-gesture-handler';
import { registerRootComponent } from 'expo';
import App from './App';

// Register the root component for both Expo Go / Dev Client and standalone native builds
registerRootComponent(App);
